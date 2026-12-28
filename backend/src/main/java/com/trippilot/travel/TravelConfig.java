package com.trippilot.travel;

import java.time.LocalDateTime;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Chooses who supplies each kind of travel. Swapping in a real provider means changing one bean. */
@Configuration
class TravelConfig {

    @Bean
    BookingGateway bookingGateway(SimulatorClient simulator) {
        return new BookingGateway() {
            @Override
            public String book(String offerId, String idempotencyKey) {
                return simulator.book(offerId, idempotencyKey);
            }

            @Override
            public void cancel(String idempotencyKey) {
                simulator.cancel(idempotencyKey);
            }

            @Override
            public void reschedule(String reference, LocalDateTime startsAt) {
                simulator.reschedule(reference, startsAt);
            }
        };
    }

    @Bean
    TransportProvider flightProvider(SimulatorClient simulator) {
        return simulator::flights;
    }

    @Bean
    TransportProvider trainProvider(SimulatorClient simulator) {
        return simulator::trains;
    }

    @Bean
    TransportProvider busProvider(SimulatorClient simulator) {
        return simulator::buses;
    }

    @Bean
    HotelProvider hotelProvider(SimulatorClient simulator) {
        return simulator::hotels;
    }

    @Bean
    CabProvider cabProvider(SimulatorClient simulator) {
        return simulator::cabs;
    }

    @Bean
    TableProvider tableProvider(SimulatorClient simulator) {
        return simulator::tables;
    }
}
