package com.example.cxy.achitectureclass.controller;

import com.example.cxy.achitectureclass.dao.ShopitemDao;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

/** Only expose explicitly named assets with the H2 demo fixtures. */
@Profile("demo & !mysql")
@RestController
@RequestMapping("/demo")
@RequiredArgsConstructor
public class OrderDemoController {
    private final ShopitemDao listings;
    private final String session = UUID.randomUUID().toString();

    private ResponseEntity<Resource> asset(String name, String type) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header("Content-Type", type + ";charset=UTF-8")
                .header("Content-Security-Policy",
                        "default-src 'self'; frame-ancestors 'none'; base-uri 'none'; object-src 'none'")
                .body(new ClassPathResource("order-demo/" + name));
    }

    @GetMapping({"", "/"})
    public ResponseEntity<Resource> home() {
        return asset("index.html", "text/html");
    }

    @GetMapping("/app.js")
    public ResponseEntity<Resource> script() {
        return asset("app.js", "application/javascript");
    }

    @GetMapping("/app.css")
    public ResponseEntity<Resource> styles() {
        return asset("app.css", "text/css");
    }

    @GetMapping("/catalog")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> catalog() {
        // Only the two seeded listings. No accounts or Hibernate entities are serialized.
        var products = listings.findAllById(List.of(1L, 2L)).stream()
                .sorted(Comparator.comparing(row -> row.getId()))
                .map(row -> Map.of("id", row.getId(), "shopId", row.getShop().getId(),
                        "shopName", row.getShop().getShopName(), "name", row.getItem().getItemName(),
                        "price", row.getItem().getPrice(), "active", row.getUpload() == 1))
                .collect(Collectors.toList());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Map.of("session", session, "customerId", 1L, "products", products));
    }
}
