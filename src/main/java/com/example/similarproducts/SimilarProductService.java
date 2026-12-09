package com.example.similarproducts;

import java.util.List;

import org.springframework.stereotype.Service;

@Service
public class SimilarProductService {

    private final ProductApiClient productApiClient;

    public SimilarProductService(ProductApiClient productApiClient) {
        this.productApiClient = productApiClient;
    }

    public List<ProductDetail> getSimilarProducts(String productId) {
        return productApiClient.getSimilarIds(productId).stream()
                .distinct()
                .map(productApiClient::getProductDetail)
                .toList();
    }
}
