package com.trippilot.simulator;

import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * An Indian town where long journeys start and end. Every one of them has a bus stand. Coordinates are approximate.
 *
 * @param hills the road climbs up to it, so buses are slow
 */
public record Hub(String city, double latitude, double longitude, boolean airport, boolean station, boolean hills) {

    static final List<Hub> ALL = List.of(
            both("Delhi", 28.61, 77.21), both("Mumbai", 19.08, 72.88),
            both("Bengaluru", 12.97, 77.59), both("Chennai", 13.08, 80.27),
            both("Hyderabad", 17.39, 78.49), both("Kolkata", 22.57, 88.36),
            both("Pune", 18.52, 73.86), both("Ahmedabad", 23.02, 72.57),
            both("Jaipur", 26.91, 75.79), both("Udaipur", 24.58, 73.71),
            both("Jodhpur", 26.24, 73.02), both("Goa", 15.27, 73.96),
            both("Kochi", 9.97, 76.28), both("Thiruvananthapuram", 8.52, 76.94),
            both("Kozhikode", 11.25, 75.78), both("Bhubaneswar", 20.27, 85.84),
            both("Lucknow", 26.85, 80.95), both("Varanasi", 25.32, 82.99),
            both("Patna", 25.59, 85.14), both("Gaya", 24.80, 85.00),
            both("Ranchi", 23.34, 85.31), both("Raipur", 21.25, 81.63),
            both("Nagpur", 21.15, 79.09), both("Indore", 22.72, 75.86),
            both("Bhopal", 23.26, 77.41), both("Surat", 21.17, 72.83),
            both("Vadodara", 22.31, 73.18), both("Rajkot", 22.30, 70.80),
            both("Chandigarh", 30.73, 76.78), both("Amritsar", 31.63, 74.87),
            both("Jammu", 32.73, 74.87), both("Dehradun", 30.32, 78.03),
            both("Agra", 27.18, 78.01), both("Guwahati", 26.14, 91.74),
            both("Siliguri", 26.70, 88.40), both("Visakhapatnam", 17.69, 83.22),
            both("Vijayawada", 16.51, 80.65), both("Tirupati", 13.63, 79.42),
            both("Madurai", 9.93, 78.12), both("Coimbatore", 11.02, 76.96),
            both("Mangaluru", 12.91, 74.86),
            both("Prayagraj", 25.45, 81.83), both("Kanpur", 26.45, 80.35),
            both("Ayodhya", 26.79, 82.20), both("Gorakhpur", 26.76, 83.37),
            both("Bareilly", 28.34, 79.41), both("Gwalior", 26.22, 78.18),
            both("Jabalpur", 23.16, 79.95), both("Khajuraho", 24.85, 79.93),
            both("Jaisalmer", 26.91, 70.92), both("Bikaner", 28.01, 73.32),
            both("Bhuj", 23.25, 69.67), both("Jamnagar", 22.47, 70.07),
            both("Chhatrapati Sambhajinagar", 19.86, 75.31), both("Kolhapur", 16.70, 74.24),
            both("Nashik", 19.95, 73.84), both("Hubballi", 15.35, 75.14),
            both("Belagavi", 15.86, 74.51), both("Kannur", 11.87, 75.37),
            both("Tiruchirappalli", 10.80, 78.69), both("Rajahmundry", 17.00, 81.78),
            both("Darbhanga", 26.15, 85.90), both("Jharsuguda", 21.86, 84.03),
            both("Dibrugarh", 27.47, 94.91), both("Silchar", 24.83, 92.78),
            both("Agartala", 23.83, 91.28), both("Dimapur", 25.91, 93.73),
            both("Itanagar", 27.10, 93.69),
            airport("Imphal", 24.76, 93.90), airport("Aizawl", 23.84, 92.62),
            airport("Shillong", 25.70, 91.98), airport("Dharamshala", 32.17, 76.26),
            station("Rourkela", 22.23, 84.86), station("Sambalpur", 21.47, 83.98),
            station("Cuttack", 20.47, 85.89), station("Balasore", 21.50, 86.92),
            station("Berhampur", 19.30, 84.80), station("Rayagada", 19.17, 83.42),
            station("Koraput", 18.81, 82.72), station("Jagdalpur", 19.09, 82.02),
            station("Bilaspur", 22.08, 82.15), station("Dhanbad", 23.79, 86.43),
            station("Asansol", 23.69, 86.97), station("Kharagpur", 22.34, 87.32),
            station("Digha", 21.63, 87.51), station("Malda", 25.01, 88.13),
            station("Cooch Behar", 26.32, 89.45), station("Muzaffarpur", 26.12, 85.38),
            station("Bhagalpur", 25.24, 86.97), station("Jhansi", 25.44, 78.55),
            station("Moradabad", 28.83, 78.77), station("Meerut", 28.98, 77.67),
            station("Mathura", 27.48, 77.67), station("Satna", 24.57, 80.83),
            station("Ujjain", 23.18, 75.78), station("Kota", 25.22, 75.88),
            station("Ajmer", 26.46, 74.64), station("Abu Road", 24.48, 72.78),
            station("Dwarka", 22.24, 68.97), station("Veraval", 20.91, 70.37),
            station("Bhavnagar", 21.77, 72.15), station("Shirdi", 19.77, 74.48),
            station("Solapur", 17.66, 75.91), station("Nanded", 19.15, 77.32),
            station("Amravati", 20.93, 77.75), station("Ratnagiri", 16.99, 73.35),
            station("Hosapete", 15.27, 76.39), station("Shivamogga", 13.93, 75.57),
            station("Thrissur", 10.52, 76.21), station("Tirunelveli", 8.73, 77.70),
            station("Kanniyakumari", 8.09, 77.55), station("Thanjavur", 10.78, 79.14),
            station("Salem", 11.66, 78.11), station("Puducherry", 11.93, 79.83),
            station("Mettupalayam", 11.30, 76.94), station("Warangal", 17.97, 79.60),
            station("Nellore", 14.45, 79.99), station("Kurnool", 15.83, 78.04),
            station("Pathankot", 32.27, 75.65), station("Shimla", 31.10, 77.17),
            station("Ludhiana", 30.90, 75.85), station("Hisar", 29.15, 75.72),
            station("Katra", 32.99, 74.93), station("Kathgodam", 29.27, 79.54),
            airport("Srinagar", 34.08, 74.80),
            airport("Leh", 34.15, 77.58),
            airport("Kullu", 31.88, 77.15),
            airport("Port Blair", 11.62, 92.73),
            station("Haridwar", 29.95, 78.16),
            station("Kalka", 30.84, 76.93),
            station("Mysuru", 12.30, 76.64),
            station("Jamshedpur", 22.80, 86.20),
            station("Puri", 19.81, 85.83),
            station("Rameswaram", 9.29, 79.31),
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

    private static Hub both(String city, double latitude, double longitude) {
        return new Hub(city, latitude, longitude, true, true, false);
    }

    /** Where only planes go, there are mountains. */
    private static Hub airport(String city, double latitude, double longitude) {
        return new Hub(city, latitude, longitude, true, false, true);
    }

    private static Hub station(String city, double latitude, double longitude) {
        return new Hub(city, latitude, longitude, false, true, false);
    }

    private static Hub town(String city, double latitude, double longitude) {
        return new Hub(city, latitude, longitude, false, false, false);
    }

    private static Hub hillTown(String city, double latitude, double longitude) {
        return new Hub(city, latitude, longitude, false, false, true);
    }

    static Hub nearestAirport(double latitude, double longitude) {
        return nearest(latitude, longitude, Hub::airport);
    }

    static Hub nearestStation(double latitude, double longitude) {
        return nearest(latitude, longitude, Hub::station);
    }

    static Hub nearestBusStand(double latitude, double longitude) {
        return nearest(latitude, longitude, hub -> true);
    }

    private static Hub nearest(double latitude, double longitude, Predicate<Hub> filter) {
        return ALL.stream()
                .filter(filter)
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
