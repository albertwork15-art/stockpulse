package com.stockpulse.config;

import com.stockpulse.domain.Product;
import com.stockpulse.repository.ProductRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class DataSeeder implements CommandLineRunner {

    private final ProductRepository productRepository;

    public DataSeeder(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Override
    public void run(String... args) {
        if (productRepository.count() > 0) {
            return;
        }

        productRepository.saveAll(List.of(
                new Product("GPU-RTX-5090", "NVIDIA RTX 5090 Founders", new BigDecimal("1999.00"), 8),
                new Product("CPU-R9-9950X", "AMD Ryzen 9 9950X", new BigDecimal("649.00"), 12),
                new Product("KEY-HHKB-PRO", "HHKB Professional Hybrid", new BigDecimal("299.00"), 15)
        ));
    }
}
