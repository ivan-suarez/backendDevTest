package com.example.similarproducts;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestClient;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SimilarProductControllerTest {

    private static final String BASE_URL = "http://localhost:3001";
    private static final String SHIRT =
            """
            {"id":"1","name":"Shirt","price":9.99,"availability":true}
            """;
    private static final String DRESS =
            """
            {"id":"2","name":"Dress","price":19.99,"availability":true}
            """;

    @ParameterizedTest
    @CsvSource({"4, 5, NOT_FOUND", "5, 6, INTERNAL_SERVER_ERROR"})
    void returnsSuccessfulDetailsInOrderWhenOneDetailFails(
            String productId, String failingDetailId, HttpStatus upstreamStatus) throws Exception {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer upstream = MockRestServiceServer.bindTo(builder).ignoreExpectOrder(true).build();
        ProductApiClient client = new ProductApiClient(builder, BASE_URL);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(
                new SimilarProductController(new SimilarProductService(client))).build();

        upstream.expect(requestTo(BASE_URL + "/product/" + productId + "/similarids"))
                .andRespond(withSuccess("[1,2," + failingDetailId + "]", MediaType.APPLICATION_JSON));
        upstream.expect(requestTo(BASE_URL + "/product/1"))
                .andRespond(withSuccess(SHIRT, MediaType.APPLICATION_JSON));
        upstream.expect(requestTo(BASE_URL + "/product/2"))
                .andRespond(withSuccess(DRESS, MediaType.APPLICATION_JSON));
        upstream.expect(requestTo(BASE_URL + "/product/" + failingDetailId))
                .andRespond(withStatus(upstreamStatus));

        mvc.perform(get("/product/{productId}/similar", productId))
                .andExpect(status().isOk())
                .andExpect(content().json("[" + SHIRT + "," + DRESS + "]", JsonCompareMode.STRICT));
        upstream.verify();
    }
}
