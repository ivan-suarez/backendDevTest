package com.example.similarproducts;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class SimilarProductConfiguration {

    @Bean(destroyMethod = "shutdownNow")
    ExecutorService detailExecutor(
            @Value("${products.api.detail-concurrency}") int concurrency,
            @Value("${products.api.detail-queue-capacity}") int queueCapacity) {
        return new ThreadPoolExecutor(concurrency, concurrency, 0, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(queueCapacity), Thread.ofVirtual().name("product-detail-", 0).factory());
    }
}
