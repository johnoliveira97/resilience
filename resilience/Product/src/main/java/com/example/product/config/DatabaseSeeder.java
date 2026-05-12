package com.example.product.config;

import com.example.product.entity.Product;
import com.example.product.repository.ProductRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;

@Configuration
public class DatabaseSeeder {

    @Bean
    CommandLineRunner seedProducts(ProductRepository repository) {
        return args -> {
            if (repository.count() > 0) {
                return;
            }
            repository.save(new Product("Notebook Gamer", "Notebook com 16GB RAM e SSD 1TB", new BigDecimal("5800.00"), 10));
            repository.save(new Product("Mouse Sem Fio", "Mouse ergonômico para trabalho", new BigDecimal("120.00"), 50));
            repository.save(new Product("Teclado Mecânico", "Teclado ABNT2 switch brown", new BigDecimal("350.00"), 25));
        };
    }
}
