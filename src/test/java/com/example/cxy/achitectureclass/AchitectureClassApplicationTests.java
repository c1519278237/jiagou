package com.example.cxy.achitectureclass;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
@AutoConfigureMockMvc
class AchitectureClassApplicationTests {

    @Autowired MockMvc mvc;

    @Test
    void demoIsNotServedByDefault() throws Exception {
        for (String path : new String[]{"/demo/", "/demo/app.js", "/demo/app.css", "/demo/catalog",
                                        "/order-demo/index.html"}) {
            mvc.perform(get(path)).andExpect(status().isNotFound());
        }
    }

    @Test
    void contextLoads() {
    }

}
