package com.example.similarproducts;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ProductApiClientTest {

    private static final String BASE_URL = "http://localhost:3001";

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final ProductApiClient client = new ProductApiClient(builder, BASE_URL);

    @Test
    void readsNumericIdsAsStringsInResponseOrder() {
        server.expect(requestTo(BASE_URL + "/product/1/similarids"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[2,3,4]", MediaType.APPLICATION_JSON));

        assertThat(client.getSimilarIds("1")).containsExactly("2", "3", "4");
        server.verify();
    }

    @Test
    void readsProductDetailIncludingPriceAndAvailability() {
        server.expect(requestTo(BASE_URL + "/product/3"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"id":"3","name":"Blazer","price":29.99,"availability":false}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.getProductDetail("3"))
                .isEqualTo(new ProductDetail("3", "Blazer", new BigDecimal("29.99"), false));
        server.verify();
    }
}
