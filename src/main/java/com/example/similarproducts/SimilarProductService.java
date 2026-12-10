package com.example.similarproducts;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SimilarProductService {

    private final ProductApiClient productApiClient;

    public SimilarProductService(ProductApiClient productApiClient) {
        this.productApiClient = productApiClient;
    }

    public List<ProductDetail> getSimilarProducts(String productId) {
        var similarIds = new LinkedHashSet<>(getSimilarIds(productId));
        List<ProductDetail> details = new ArrayList<>();

        for (String id : similarIds) {
            try {
                details.add(productApiClient.getProductDetail(id));
            } catch (HttpClientErrorException.NotFound | HttpServerErrorException.InternalServerError ignored) {
                // A failed detail lookup should not discard the other products.
            }
        }

        if (!similarIds.isEmpty() && details.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Could not retrieve any similar product details");
        }

        return details;
    }

    private List<String> getSimilarIds(String productId) {
        try {
            return productApiClient.getSimilarIds(productId);
        } catch (HttpClientErrorException.NotFound exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found", exception);
        } catch (HttpServerErrorException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Could not retrieve similar product IDs", exception);
        }
    }
}
