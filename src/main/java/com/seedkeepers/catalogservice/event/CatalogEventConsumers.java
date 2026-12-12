package com.seedkeepers.catalogservice.event;

import java.util.function.Consumer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CatalogEventConsumers {

    @Bean
    Consumer<OrderPlaced> orderPlaced(OrderPlacedHandler handler) {
        return handler::handle;
    }
}