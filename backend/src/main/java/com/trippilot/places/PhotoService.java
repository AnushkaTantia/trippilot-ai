package com.trippilot.places;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.HtmlUtils;

import com.trippilot.common.provider.ProviderCalls;
import com.trippilot.common.provider.ProviderException;
import com.trippilot.common.store.JsonCache;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;

/**
 * Finds free photos of sights. A sight is looked up by its name, and the article must also be about
 * something at the same place: there are hundreds of temples with the same name in India.
 */
@Service
public class PhotoService {

    /** A sight to find a photo for. */
    public record Subject(String id, String name, Point point) { }

    private static final Logger log = LoggerFactory.getLogger(PhotoService.class);
    private static final Duration CACHE_TIME = Duration.ofDays(7);
    private static final TypeReference<Map<String, Photo>> PHOTOS = new TypeReference<>() { };
    /** Wikipedia answers at most this many titles at once. */
    private static final int BATCH = 50;
    /** Articles about beaches and hills give one point for a large area. */
    private static final double SAME_PLACE_KM = 5;
    private static final int WIDTH = 500;

    private final boolean enabled;
    private final RestClient wikipedia;
    private final RestClient commons;
    private final ProviderCalls calls;
    private final JsonCache cache;

    public PhotoService(PhotoProperties settings, ProviderCalls calls, JsonCache cache) {
        this.enabled = settings.enabled();
        this.wikipedia = client(settings.wikipediaUrl(), settings);
        this.commons = client(settings.commonsUrl(), settings);
        this.calls = calls;
        this.cache = cache;
    }

    private static RestClient client(String url, PhotoProperties settings) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(8));
        return RestClient.builder().baseUrl(url).requestFactory(factory)
                .defaultHeader(HttpHeaders.USER_AGENT, settings.userAgent()).build();
    }

    /**
     * Photos by the id of the sight. Sights without a free photo are left out, and a problem with the
     * photos never hides the sights themselves.
     */
    public Map<String, Photo> find(String town, Collection<Subject> subjects) {
        if (!enabled || subjects.isEmpty()) {
            return Map.of();
        }
        try {
            return cache.get("photos:" + keyOf(town, subjects), CACHE_TIME, PHOTOS, () -> search(town, subjects));
        } catch (ProviderException | RestClientException e) {
            log.warn("Photos are unavailable: {}", e.getMessage());
            return Map.of();
        }
    }

    /** The same sights in another order have the same photos. */
    private static String keyOf(String town, Collection<Subject> subjects) {
        String question = town.toLowerCase(Locale.ROOT) + subjects.stream()
                .sorted(Comparator.comparing(Subject::id)).map(Subject::toString).collect(Collectors.joining());
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(question.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private Map<String, Photo> search(String town, Collection<Subject> subjects) {
        Set<String> titles = new LinkedHashSet<>();
        subjects.forEach(subject -> titles.addAll(titlesOf(subject, town)));
        Map<String, Article> articles = articles(new ArrayList<>(titles));

        Map<String, String> files = new LinkedHashMap<>();
        for (Subject subject : subjects) {
            titlesOf(subject, town).stream().map(articles::get).filter(Objects::nonNull)
                    .filter(article -> article.point().distanceTo(subject.point()) <= SAME_PLACE_KM)
                    .findFirst().ifPresent(article -> files.put(subject.id(), article.file()));
        }
        Map<String, Photo> photos = photos(new ArrayList<>(new LinkedHashSet<>(files.values())));
        Map<String, Photo> result = new LinkedHashMap<>();
        files.forEach((id, file) -> {
            if (photos.containsKey(file)) {
                result.put(id, photos.get(file));
            }
        });
        return result;
    }

    /** "Jagannath Temple" is many places, "Jagannath Temple, Puri" is one. */
    private static List<String> titlesOf(Subject subject, String town) {
        // "Golden Temple (Harmandir Sahib)": the second name helps people, but is not part of the title.
        String name = subject.name().replaceAll("(?<=\\S)\\s*\\([^)]*\\)", "");
        return Stream.of(subject.name(), name, name + ", " + town).distinct()
                .map(title -> title.replaceAll("[#<>\\[\\]{}|\\p{Cntrl}]", " ").replaceAll("\\s+", " ").strip())
                .filter(title -> !title.isBlank() && title.length() <= 120).toList();
    }

    private record Article(String file, Point point) { }

    private Map<String, Article> articles(List<String> titles) {
        Map<String, Article> found = new HashMap<>();
        for (List<String> batch : batches(titles)) {
            JsonNode query = ask("Wikipedia", wikipedia, Map.of("titles", String.join("|", batch),
                    "redirects", "1", "prop", "pageimages|coordinates", "piprop", "name", "pilicense", "free",
                    "pilimit", "50", "colimit", "max"));
            Map<String, String> otherNames = new HashMap<>();
            for (String kind : List.of("normalized", "redirects")) {
                query.path(kind).forEach(name ->
                        otherNames.put(name.path("from").asString(""), name.path("to").asString("")));
            }
            Map<String, Article> byTitle = new HashMap<>();
            for (JsonNode page : query.path("pages")) {
                JsonNode position = page.path("coordinates").path(0);
                String file = page.path("pageimage").asString("");
                if (position.has("lat") && isPhoto(file)) {
                    byTitle.put(page.path("title").asString(""), new Article(file.replace('_', ' '),
                            new Point(position.path("lat").asDouble(), position.path("lon").asDouble())));
                }
            }
            for (String title : batch) {
                // First the usual spelling of the title, then the article it leads to.
                String usual = otherNames.getOrDefault(title, title);
                Article article = byTitle.get(otherNames.getOrDefault(usual, usual));
                if (article != null) {
                    found.put(title, article);
                }
            }
        }
        return found;
    }

    /** Not a map, a logo or a drawing. */
    private static boolean isPhoto(String file) {
        String name = file.toLowerCase(Locale.ROOT);
        return name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".webp");
    }

    private Map<String, Photo> photos(List<String> files) {
        Map<String, Photo> found = new HashMap<>();
        for (List<String> batch : batches(files)) {
            JsonNode query = ask("Wikimedia Commons", commons, Map.of(
                    "titles", String.join("|", batch.stream().map(file -> "File:" + file).toList()),
                    "prop", "imageinfo", "iiprop", "url|extmetadata", "iiurlwidth", String.valueOf(WIDTH),
                    "iiextmetadatafilter", "Artist|LicenseShortName|LicenseUrl"));
            for (JsonNode page : query.path("pages")) {
                JsonNode image = page.path("imageinfo").path(0);
                JsonNode about = image.path("extmetadata");
                String license = text(about, "LicenseShortName");
                String url = https(image.path("thumburl").asString("").split("\\?")[0]);
                String author = text(about, "Artist");
                // Without a licence and a name to credit, the photo may not be shown.
                if (url != null && !license.isBlank() && !author.isBlank()) {
                    found.put(page.path("title").asString("").replaceFirst("^File:", ""),
                            new Photo(url, https(image.path("descriptionurl").asString("")), author, license,
                                    https(text(about, "LicenseUrl"))));
                }
            }
        }
        return found;
    }

    /** These texts are written by many people and contain HTML. */
    private static String text(JsonNode about, String name) {
        String html = about.path(name).path("value").asString("");
        String text = HtmlUtils.htmlUnescape(html.replaceAll("<[^>]*>", " ")).replaceAll("\\s+", " ").strip();
        return text.length() > 100 ? text.substring(0, 99) + "…" : text;
    }

    private static String https(String url) {
        return url.startsWith("https://") ? url : null;
    }

    private JsonNode ask(String name, RestClient client, Map<String, String> question) {
        LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.setAll(question);
        form.add("action", "query");
        form.add("format", "json");
        form.add("formatversion", "2");
        JsonNode body = calls.call(name, () -> client.post().uri("/w/api.php")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(JsonNode.class));
        // Mistakes and overload are reported with "200 OK".
        if (body == null || body.has("error")) {
            throw new ProviderException(name + " did not answer the question.");
        }
        return body.path("query");
    }

    private static List<List<String>> batches(List<String> all) {
        List<List<String>> batches = new ArrayList<>();
        for (int start = 0; start < all.size(); start += BATCH) {
            batches.add(all.subList(start, Math.min(start + BATCH, all.size())));
        }
        return batches;
    }
}
