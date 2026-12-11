package com.example.similarproducts;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SimilarProductService {

    private final ProductApiClient productApiClient;
    private final ExecutorService detailExecutor;
    private final Duration requestBudget;

    public SimilarProductService(ProductApiClient productApiClient,
            @Qualifier("detailExecutor") ExecutorService detailExecutor,
            @Value("${products.api.request-budget}") Duration requestBudget) {
        this.productApiClient = productApiClient;
        this.detailExecutor = detailExecutor;
        this.requestBudget = requestBudget;
    }

    public List<ProductDetail> getSimilarProducts(String productId) {
        long deadline = System.nanoTime() + requestBudget.toNanos();
        var similarIds = new LinkedHashSet<>(getSimilarIds(productId));
        if (similarIds.isEmpty()) {
            return List.of();
        }

        List<ProductDetail> details = new ArrayList<>();
        for (String id : similarIds) {
            long remainingNanos = deadline - System.nanoTime();
            if (remainingNanos <= 0) {
                break;
            }
            getDetailWithinBudget(id, remainingNanos).ifPresent(details::add);
        }
        if (details.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Could not retrieve any similar product details");
        }

        return details;
    }

    private Optional<ProductDetail> getDetailWithinBudget(String id, long remainingNanos) {
        try {
            // The timed call cancels the lookup if it uses up the remaining request budget.
            Future<Optional<ProductDetail>> result = detailExecutor.<Optional<ProductDetail>>invokeAll(
                    List.of(() -> getAvailableDetail(id)),
                    remainingNanos, TimeUnit.NANOSECONDS).getFirst();
            return result.isCancelled() ? Optional.empty() : result.get();
        } catch (RejectedExecutionException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Detail lookup capacity exhausted", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Detail lookup interrupted", exception);
        } catch (ExecutionException exception) {
            throw new IllegalStateException("Unexpected detail lookup failure", exception.getCause());
        }
    }

    private Optional<ProductDetail> getAvailableDetail(String id) {
        try {
            return Optional.ofNullable(productApiClient.getProductDetail(id));
        } catch (HttpClientErrorException.NotFound | HttpServerErrorException | ResourceAccessException exception) {
            return Optional.empty();
        }
    }

    private List<String> getSimilarIds(String productId) {
        try {
            return productApiClient.getSimilarIds(productId);
        } catch (HttpClientErrorException.NotFound exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found", exception);
        } catch (HttpServerErrorException | ResourceAccessException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Could not retrieve similar product IDs", exception);
        }
    }
}
