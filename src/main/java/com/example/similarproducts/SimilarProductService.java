package com.example.similarproducts;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;

@Service
public class SimilarProductService {

    private final ProductApiClient productApiClient;

    public SimilarProductService(ProductApiClient productApiClient) {
        this.productApiClient = productApiClient;
    }

    public List<ProductDetail> getSimilarProducts(String productId) {
        var similarIds = new LinkedHashSet<>(productApiClient.getSimilarIds(productId));
        List<ProductDetail> details = new ArrayList<>();

        for (String id : similarIds) {
            try {
                details.add(productApiClient.getProductDetail(id));
            } catch (HttpClientErrorException.NotFound | HttpServerErrorException.InternalServerError ignored) {
                // A failed detail lookup should not discard the other products.
            }
        }

        return details;
    }
}
