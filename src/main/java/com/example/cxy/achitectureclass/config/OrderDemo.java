package com.example.cxy.achitectureclass.config;

import com.example.cxy.achitectureclass.dao.*;
import com.example.cxy.achitectureclass.entity.*;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import javax.sql.DataSource;

@Component
@Profile("demo & !mysql")
@RequiredArgsConstructor
public class OrderDemo implements ApplicationRunner {
    private final DataSource source;
    private final CustomerDao customers;
    private final ShopDao shops;
    private final ItemDao items;
    private final ShopitemDao listings;

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        try (var connection = source.getConnection()) {
            if (!connection.getMetaData().getURL().startsWith("jdbc:h2:mem:")) {
                throw new IllegalStateException("Demo requires in-memory H2");
            }
        }
        customers.save(new Customer());
        for (String name : new String[]{"东店", "西店"}) {
            Shop shop = new Shop();
            shop.setShopName(name);
            shops.save(shop);
            Item product = new Item();
            product.setItemName(name + "示例商品");
            product.setPrice("12.50");
            items.save(product);
            ShopItem listing = new ShopItem();
            listing.setShop(shop);
            listing.setItem(product);
            listing.setUpload(1);
            listings.save(listing);
        }
    }
}
