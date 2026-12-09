package com.example.similarproducts;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class ProductApiClient {

    private static final ParameterizedTypeReference<List<String>> SIMILAR_IDS_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient restClient;

    public ProductApiClient(RestClient.Builder builder, @Value("${products.api.base-url}") String baseUrl) {
        this.restClient = builder.baseUrl(baseUrl).build();
    }

    public List<String> getSimilarIds(String productId) {
        return restClient.get()
                .uri("/product/{productId}/similarids", productId)
                .retrieve()
                .body(SIMILAR_IDS_TYPE);
    }

    public ProductDetail getProductDetail(String productId) {
        return restClient.get()
                .uri("/product/{productId}", productId)
                .retrieve()
                .body(ProductDetail.class);
    }
}
