package com.trippilot.simulator;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * An Indian town with a bus stand, and often with an airport. Railway stations are in
 * {@link Timetable}. Coordinates are approximate.
 *
 * @param hills the road climbs up to it, so buses are slow
 */
public record Hub(String city, double latitude, double longitude, boolean airport, boolean hills) {

    static final List<Hub> ALL = List.of(
            city("Delhi", 28.61, 77.21), city("Mumbai", 19.08, 72.88),
            city("Bengaluru", 12.97, 77.59), city("Chennai", 13.08, 80.27),
            city("Hyderabad", 17.39, 78.49), city("Kolkata", 22.57, 88.36),
            city("Pune", 18.52, 73.86), city("Ahmedabad", 23.02, 72.57),
            city("Jaipur", 26.91, 75.79), city("Udaipur", 24.58, 73.71),
            city("Jodhpur", 26.24, 73.02), city("Goa", 15.27, 73.96),
            city("Kochi", 9.97, 76.28), city("Thiruvananthapuram", 8.52, 76.94),
            city("Kozhikode", 11.25, 75.78), city("Bhubaneswar", 20.27, 85.84),
            city("Lucknow", 26.85, 80.95), city("Varanasi", 25.32, 82.99),
            city("Patna", 25.59, 85.14), city("Gaya", 24.80, 85.00),
            city("Ranchi", 23.34, 85.31), city("Raipur", 21.25, 81.63),
            city("Nagpur", 21.15, 79.09), city("Indore", 22.72, 75.86),
            city("Bhopal", 23.26, 77.41), city("Surat", 21.17, 72.83),
            city("Vadodara", 22.31, 73.18), city("Rajkot", 22.30, 70.80),
            city("Chandigarh", 30.73, 76.78), city("Amritsar", 31.63, 74.87),
            city("Jammu", 32.73, 74.87), city("Dehradun", 30.32, 78.03),
            city("Agra", 27.18, 78.01), city("Guwahati", 26.14, 91.74),
            city("Siliguri", 26.70, 88.40), city("Visakhapatnam", 17.69, 83.22),
            city("Vijayawada", 16.51, 80.65), city("Tirupati", 13.63, 79.42),
            city("Madurai", 9.93, 78.12), city("Coimbatore", 11.02, 76.96),
            city("Mangaluru", 12.91, 74.86),
            city("Prayagraj", 25.45, 81.83), city("Kanpur", 26.45, 80.35),
            city("Ayodhya", 26.79, 82.20), city("Gorakhpur", 26.76, 83.37),
            city("Bareilly", 28.34, 79.41), city("Gwalior", 26.22, 78.18),
            city("Jabalpur", 23.16, 79.95), city("Khajuraho", 24.85, 79.93),
            city("Jaisalmer", 26.91, 70.92), city("Bikaner", 28.01, 73.32),
            city("Bhuj", 23.25, 69.67), city("Jamnagar", 22.47, 70.07),
            city("Chhatrapati Sambhajinagar", 19.86, 75.31), city("Kolhapur", 16.70, 74.24),
            city("Nashik", 19.95, 73.84), city("Hubballi", 15.35, 75.14),
            city("Belagavi", 15.86, 74.51), city("Kannur", 11.87, 75.37),
            city("Tiruchirappalli", 10.80, 78.69), city("Rajahmundry", 17.00, 81.78),
            city("Darbhanga", 26.15, 85.90), city("Jharsuguda", 21.86, 84.03),
            city("Dibrugarh", 27.47, 94.91), city("Silchar", 24.83, 92.78),
            city("Agartala", 23.83, 91.28), city("Dimapur", 25.91, 93.73),
            city("Itanagar", 27.10, 93.69),
            airport("Imphal", 24.76, 93.90), airport("Aizawl", 23.84, 92.62),
            airport("Shillong", 25.70, 91.98), airport("Dharamshala", 32.17, 76.26),
            town("Rourkela", 22.23, 84.86), town("Sambalpur", 21.47, 83.98),
            town("Cuttack", 20.47, 85.89), town("Balasore", 21.50, 86.92),
            town("Berhampur", 19.30, 84.80), town("Rayagada", 19.17, 83.42),
            town("Koraput", 18.81, 82.72), town("Jagdalpur", 19.09, 82.02),
            town("Bilaspur", 22.08, 82.15), town("Dhanbad", 23.79, 86.43),
            town("Asansol", 23.69, 86.97), town("Kharagpur", 22.34, 87.32),
            town("Digha", 21.63, 87.51), town("Malda", 25.01, 88.13),
            town("Cooch Behar", 26.32, 89.45), town("Muzaffarpur", 26.12, 85.38),
            town("Bhagalpur", 25.24, 86.97), town("Jhansi", 25.44, 78.55),
            town("Moradabad", 28.83, 78.77), town("Meerut", 28.98, 77.67),
            town("Mathura", 27.48, 77.67), town("Satna", 24.57, 80.83),
            town("Ujjain", 23.18, 75.78), town("Kota", 25.22, 75.88),
            town("Ajmer", 26.46, 74.64), town("Abu Road", 24.48, 72.78),
            town("Dwarka", 22.24, 68.97), town("Veraval", 20.91, 70.37),
            town("Bhavnagar", 21.77, 72.15), town("Shirdi", 19.77, 74.48),
            town("Solapur", 17.66, 75.91), town("Nanded", 19.15, 77.32),
            town("Amravati", 20.93, 77.75), town("Ratnagiri", 16.99, 73.35),
            town("Hosapete", 15.27, 76.39), town("Shivamogga", 13.93, 75.57),
            town("Thrissur", 10.52, 76.21), town("Tirunelveli", 8.73, 77.70),
            town("Kanniyakumari", 8.09, 77.55), town("Thanjavur", 10.78, 79.14),
            town("Salem", 11.66, 78.11), town("Puducherry", 11.93, 79.83),
            town("Mettupalayam", 11.30, 76.94), town("Warangal", 17.97, 79.60),
            town("Nellore", 14.45, 79.99), town("Kurnool", 15.83, 78.04),
            town("Pathankot", 32.27, 75.65), town("Shimla", 31.10, 77.17),
            town("Ludhiana", 30.90, 75.85), town("Hisar", 29.15, 75.72),
            town("Katra", 32.99, 74.93), town("Kathgodam", 29.27, 79.54),
            airport("Srinagar", 34.08, 74.80),
            airport("Leh", 34.15, 77.58),
            airport("Kullu", 31.88, 77.15),
            airport("Port Blair", 11.62, 92.73),
            town("Haridwar", 29.95, 78.16),
            town("Kalka", 30.84, 76.93),
            town("Mysuru", 12.30, 76.64),
            town("Jamshedpur", 22.80, 86.20),
            town("Puri", 19.81, 85.83),
            town("Rameswaram", 9.29, 79.31),
            // Towns that people reach by bus, because the railway ends far away.
            hillTown("Munnar", 10.09, 77.06), hillTown("Kumily", 9.61, 77.17),
            hillTown("Ooty", 11.41, 76.70), hillTown("Kodaikanal", 10.24, 77.49),
            hillTown("Yercaud", 11.78, 78.21), hillTown("Madikeri", 12.42, 75.74),
            hillTown("Kalpetta", 11.61, 76.08), hillTown("Chikkamagaluru", 13.32, 75.77),
            hillTown("Araku", 18.33, 82.87), hillTown("Srisailam", 16.07, 78.87),
            hillTown("Mahabaleshwar", 17.92, 73.66), hillTown("Saputara", 20.58, 73.75),
            hillTown("Mount Abu", 24.59, 72.71), hillTown("Pachmarhi", 22.47, 78.43),
            hillTown("Nainital", 29.39, 79.45), hillTown("Almora", 29.60, 79.66),
            hillTown("Mussoorie", 30.46, 78.07), hillTown("Joshimath", 30.55, 79.56),
            hillTown("Uttarkashi", 30.73, 78.44), hillTown("Guptkashi", 30.52, 79.08),
            hillTown("Manali", 32.24, 77.19), hillTown("Dalhousie", 32.54, 75.97),
            hillTown("Reckong Peo", 31.54, 78.27), hillTown("Kaza", 32.23, 78.07),
            hillTown("Kargil", 34.56, 76.13), hillTown("Pahalgam", 34.01, 75.32),
            hillTown("Darjeeling", 27.04, 88.26), hillTown("Kalimpong", 27.06, 88.47),
            hillTown("Gangtok", 27.33, 88.61), hillTown("Pelling", 27.30, 88.24),
            hillTown("Tawang", 27.59, 91.86), hillTown("Kohima", 25.67, 94.11),
            town("Rishikesh", 30.09, 78.27), town("Pushkar", 26.49, 74.55),
            town("Sawai Madhopur", 26.02, 76.35), town("Orchha", 25.35, 78.64),
            town("Chitrakoot", 25.18, 80.86), town("Omkareshwar", 22.24, 76.15),
            town("Mandu", 22.34, 75.40), town("Bodh Gaya", 24.70, 84.99),
            town("Konark", 19.89, 86.09), town("Alibag", 18.64, 72.87),
            town("Malvan", 16.06, 73.47), town("Gokarna", 14.55, 74.32),
            town("Udupi", 13.34, 74.74), town("Mahabalipuram", 12.62, 80.19),
            town("Alappuzha", 9.50, 76.34), town("Diu", 20.71, 70.98),
            town("Daman", 20.41, 72.83), town("Tezpur", 26.63, 92.80),
            town("Kaziranga", 26.64, 93.60));

    private record Place(double latitude, double longitude) { }

    /** Airports more than 7 km from the middle of their city. People miss a flight if the way there is too short. */
    private static final Map<String, Place> FAR_AIRPORTS = Map.ofEntries(
            Map.entry("Delhi", new Place(28.56, 77.10)), Map.entry("Bengaluru", new Place(13.20, 77.71)),
            Map.entry("Chennai", new Place(12.99, 80.17)), Map.entry("Hyderabad", new Place(17.24, 78.43)),
            Map.entry("Kolkata", new Place(22.65, 88.45)), Map.entry("Pune", new Place(18.58, 73.92)),
            Map.entry("Ahmedabad", new Place(23.07, 72.63)), Map.entry("Jaipur", new Place(26.82, 75.81)),
            Map.entry("Udaipur", new Place(24.62, 73.90)), Map.entry("Goa", new Place(15.38, 73.83)),
            Map.entry("Kochi", new Place(10.15, 76.39)), Map.entry("Kozhikode", new Place(11.14, 75.95)),
            Map.entry("Lucknow", new Place(26.76, 80.89)), Map.entry("Varanasi", new Place(25.45, 82.86)),
            Map.entry("Gaya", new Place(24.74, 84.95)), Map.entry("Raipur", new Place(21.18, 81.74)),
            Map.entry("Nagpur", new Place(21.09, 79.05)), Map.entry("Bhopal", new Place(23.29, 77.34)),
            Map.entry("Surat", new Place(21.11, 72.74)), Map.entry("Rajkot", new Place(22.39, 71.02)),
            Map.entry("Amritsar", new Place(31.71, 74.80)), Map.entry("Dehradun", new Place(30.19, 78.18)),
            Map.entry("Guwahati", new Place(26.11, 91.59)), Map.entry("Siliguri", new Place(26.68, 88.33)),
            Map.entry("Vijayawada", new Place(16.53, 80.80)), Map.entry("Tirupati", new Place(13.63, 79.54)),
            Map.entry("Madurai", new Place(9.84, 78.09)), Map.entry("Coimbatore", new Place(11.03, 77.04)),
            Map.entry("Prayagraj", new Place(25.44, 81.73)), Map.entry("Kanpur", new Place(26.40, 80.41)),
            Map.entry("Gorakhpur", new Place(26.74, 83.45)), Map.entry("Bareilly", new Place(28.42, 79.45)),
            Map.entry("Gwalior", new Place(26.29, 78.23)), Map.entry("Jabalpur", new Place(23.18, 80.05)),
            Map.entry("Bikaner", new Place(28.07, 73.21)), Map.entry("Belagavi", new Place(15.86, 74.62)),
            Map.entry("Kannur", new Place(11.92, 75.55)), Map.entry("Rajahmundry", new Place(17.11, 81.82)),
            Map.entry("Dibrugarh", new Place(27.48, 95.02)), Map.entry("Silchar", new Place(24.91, 92.98)),
            Map.entry("Itanagar", new Place(26.97, 93.64)), Map.entry("Nashik", new Place(20.12, 73.91)),
            Map.entry("Chhatrapati Sambhajinagar", new Place(19.86, 75.40)),
            Map.entry("Srinagar", new Place(33.99, 74.77)));

    private static final List<Hub> AIRPORTS = ALL.stream().filter(Hub::airport).map(Hub::atItsAirport).toList();

    private Hub atItsAirport() {
        Place place = FAR_AIRPORTS.get(city);
        return place == null ? this : new Hub(city, place.latitude, place.longitude, airport, hills);
    }

    private static Hub city(String city, double latitude, double longitude) {
        return new Hub(city, latitude, longitude, true, false);
    }

    /** Where only planes go, there are mountains. */
    private static Hub airport(String city, double latitude, double longitude) {
        return new Hub(city, latitude, longitude, true, true);
    }

    private static Hub town(String city, double latitude, double longitude) {
        return new Hub(city, latitude, longitude, false, false);
    }

    private static Hub hillTown(String city, double latitude, double longitude) {
        return new Hub(city, latitude, longitude, false, true);
    }

    /** At the place of the airport itself, not in the middle of the city. */
    static Hub nearestAirport(double latitude, double longitude) {
        return nearest(AIRPORTS, latitude, longitude);
    }

    static Hub nearestBusStand(double latitude, double longitude) {
        return nearest(ALL, latitude, longitude);
    }

    private static Hub nearest(List<Hub> hubs, double latitude, double longitude) {
        return hubs.stream()
                .min(Comparator.comparingDouble(hub ->
                        distanceKm(latitude, longitude, hub.latitude, hub.longitude)))
                .orElseThrow();
    }

    double distanceTo(Hub other) {
        return distanceKm(latitude, longitude, other.latitude, other.longitude);
    }

    /** Great-circle distance (haversine formula). */
    static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.pow(Math.sin(dLon / 2), 2);
        return 6371 * 2 * Math.asin(Math.sqrt(a));
    }
}
