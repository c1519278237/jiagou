package com.example.cxy.achitectureclass;

import com.example.cxy.achitectureclass.dao.*;
import com.example.cxy.achitectureclass.entity.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "server.address=127.0.0.1", "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.url=jdbc:h2:mem:testOrders;MODE=MySQL;NON_KEYWORDS=USER,VALUE,ORDER",
    "spring.jpa.open-in-view=false"
})
@ActiveProfiles("demo")
class OrderLifecycleTest {
    @LocalServerPort int port;
    @Autowired ObjectMapper mapper;
    @Autowired OrderDao orders;
    @Autowired LineItemDao lines;
    @Autowired ShopDao shops;
    @Autowired ShopitemDao listings;
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final String DETAILS = "/lineItem/getLineItemsInfoForOrder?orderId=";
    private static final String BASIC = "{\"customerId\":1,\"shopId\":1}";
    private static final String ITEM = "{\"shopItemId\":1,\"quantity\":2}";

    private HttpResponse<String> send(String path, String json) throws Exception {
        var req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10));
        if (json != null) req.header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json));
        return HTTP.send(req.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private String call(String path, String body, int status) throws Exception {
        var response = send(path, body);
        assertEquals(status, response.statusCode(), path + " " + response.body());
        if (status >= 400) assertTrue(mapper.readTree(response.body()).has("code"));
        return response.body();
    }

    @Test
    void demoAssetsAndCatalogAreAvailableWithoutAccounts() throws Exception {
        assertTrue(call("/demo/", null, 200).contains("/demo/app.js"));
        assertTrue(call("/demo/app.js", null, 200).contains("/order/create"));
        assertTrue(call("/demo/app.css", null, 200).contains("body"));
        var response = send("/demo/catalog", null);
        assertEquals("no-store", response.headers().firstValue("Cache-Control").orElse(""));
        var catalog = mapper.readTree(response.body());
        assertEquals(1, catalog.path("customerId").asInt());
        assertEquals(2, catalog.path("products").size());
        assertEquals("东店", catalog.at("/products/0/shopName").asText());
        assertEquals("12.50", catalog.at("/products/1/price").asText());
        assertFalse(response.body().contains("password"));
    }

    private String withItems(String items) {
        return BASIC.substring(0, BASIC.length()-1) + ",\"items\":" + items + "}";
    }

    private long create(String body) throws Exception {
        var text = call("/order/create", body, 200);
        assertTrue(text.startsWith("订单创建成功，订单ID: "));
        return Long.parseLong(text.substring(text.lastIndexOf(' ') + 1));
    }

    private String action(String name, long id) {
        return "/order/" + name + "?orderId=" + id;
    }

    private void change(String name, long id, int expected) throws Exception {
        String result = call(action(name, id), "", expected);
        if (expected == 200) assertEquals("true", result);
    }

    private JsonNode shopRow(int shop, long id) throws Exception {
        JsonNode list = mapper.readTree(call("/order/shop/orders?shopId=" + shop, null, 200));
        for (JsonNode row : list) if (row.get("id").asLong() == id) return row;
        return null;
    }

    @Test
    void paidThenCancelledCannotBeConfirmedOrChargedAgain() throws Exception {
        long id = create(BASIC);
        change("cancelOrder", id, 409);
        change("confirmOrder", id, 409);
        assertEquals(0, shopRow(1, id).get("state").asInt());
        assertEquals("true", call(action("payorder", id), null, 200));
        change("deleteOrder", id, 409);
        change("payorder", id, 409);
        change("cancelOrder", id, 200);
        for (String name : List.of("payorder", "confirmOrder", "cancelOrder", "deleteOrder"))
            change(name, id, 409);
        assertEquals(2, shopRow(1, id).get("state").asInt());
    }

    @Test
    void confirmationIsTerminal() throws Exception {
        long id = create(BASIC);
        change("payorder", id, 200);
        change("confirmOrder", id, 200);
        for (String name : List.of("payorder", "confirmOrder", "cancelOrder", "deleteOrder"))
            change(name, id, 409);
        assertEquals(1, shopRow(1, id).get("state").asInt());
    }

    @Test
    void deletedOrdersDisappearFromBothReadsAndCannotChange() throws Exception {
        long id = create(withItems("[" + ITEM + "]"));
        change("deleteOrder", id, 200);
        assertNull(shopRow(1, id));
        call(DETAILS + id, "", 404);
        for (String name : List.of("payorder", "confirmOrder", "cancelOrder", "deleteOrder"))
            change(name, id, 404);
        assertNotNull(orders.findById(id).orElseThrow().getDeletedTime());
    }

    @Test
    void shopAndDetailViewsMatchWithoutExposingCustomerData() throws Exception {
        long id = create(withItems("[" + ITEM + "]"));
        long west = create("{\"customerId\":1,\"shopId\":2}");
        assertNull(shopRow(2, id));
        assertNull(shopRow(1, west));
        assertEquals(2, shopRow(2, west).get("shopId").asInt());
        var row = shopRow(1, id);
        assertEquals(1, row.get("customerId").asInt());
        assertFalse(row.toString().contains("password"));
        assertFalse(row.has("customer"));
        var details = mapper.readTree(call(DETAILS + id, "", 200));
        assertEquals(row.get("orderDetails"), details);
        assertEquals("东店示例商品", details.get(0).get("itemName").asText());
        assertEquals(2, details.get(0).get("quantity").asInt());
        assertEquals(id, details.get(0).get("orderId").asLong());
        assertFalse(details.get(0).get("createTime").isNull());
    }

    @Test
    void legacyLinesRemainReadableAndRespectSoftDelete() throws Exception {
        long id = create(BASIC);
        assertEquals("[]", call(DETAILS + id, "", 200));
        LineItem entry = new LineItem();
        entry.setOrder(orders.findById(id).orElseThrow());
        entry.setQuantity(5L);
        lines.save(entry);
        var result = mapper.readTree(call(DETAILS + id, "", 200));
        assertEquals("line_item", result.get(0).get("source").asText());
        assertEquals(5, result.get(0).get("quantity").asInt());
        assertEquals(result, shopRow(1, id).get("orderDetails"));
        lines.deleteById(entry.getId());
        assertEquals("[]", call(DETAILS + id, "", 200));
    }

    @Test
    void invalidRequestsNeverInsertPartialOrders() throws Exception {
        long before = orders.count();
        for (String bad : List.of("{}", "{", "null", BASIC.replace("1", "-1"), withItems("[]"),
                withItems("null"), withItems("[null]"), withItems("[" + ITEM + "," + ITEM + "]"),
                withItems("[" + ITEM.replace(":2",":0") + "]"), withItems("[" + ITEM.replace(":2",":1.5") + "]")))
            call("/order/create", bad, 400);
        call("/order/create", BASIC.replace("customerId\":1", "customerId\":999999"), 404);
        call("/order/create", BASIC.replace("shopId\":1", "shopId\":999999"), 404);
        call("/order/create", withItems("[" + ITEM + "," + ITEM.replace(":1", ":2") + "]"), 404);
        call("/order/shop/orders?shopId=999999", null, 404);
        call("/order/shop/orders?shopId=abc", null, 400);
        call("/order/payorder", null, 400);
        call(DETAILS + "0", "", 400);
        call(DETAILS + "999999", "", 404);
        var shop = shops.save(new Shop());
        ShopItem listing = new ShopItem();
        listing.setShop(shops.findById(1L).orElseThrow());
        listings.save(listing);
        call("/order/create", withItems("[" + ITEM.replace(":1", ":" + listing.getId()) + "]"), 409);
        shops.deleteById(shop.getId());
        call("/order/create", BASIC.replace("shopId\":1", "shopId\":" + shop.getId()), 404);
        assertEquals(before, orders.count());
    }

    private List<Integer> race(long id, String... actions) throws Exception {
        CyclicBarrier gate = new CyclicBarrier(actions.length);
        ExecutorService pool = Executors.newFixedThreadPool(actions.length);
        try {
            List<Future<Integer>> calls = new ArrayList<>();
            for (String name : actions) calls.add(pool.submit(() -> {
                gate.await(5, TimeUnit.SECONDS);
                return send(action(name, id), "").statusCode();
            }));
            List<Integer> results = new ArrayList<>();
            for (var f : calls) results.add(f.get(15, TimeUnit.SECONDS));
            Collections.sort(results);
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    @RepeatedTest(3)
    void onlyOnePaymentAndOneFinalDecisionWin() throws Exception {
        long id = create(BASIC);
        assertEquals(List.of(200,409,409,409), race(id,"payorder","payorder","payorder","payorder"));
        assertEquals(3, shopRow(1, id).get("state").asInt());
        assertEquals(List.of(200,409), race(id, "cancelOrder", "confirmOrder"));
        assertTrue(Set.of(1,2).contains(shopRow(1, id).get("state").asInt()));
    }

    @RepeatedTest(3)
    void paymentAndDeletionAreMutuallyExclusive() throws Exception {
        long id = create(BASIC);
        var results = race(id, "payorder", "deleteOrder");
        var row = shopRow(1, id);
        if (row == null) assertEquals(List.of(200,404), results);
        else {
            assertEquals(3, row.get("state").asInt());
            assertEquals(List.of(200,409), results);
        }
    }
}
