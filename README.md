# 门店订单 · 软件设计与体系结构课程项目

基于[原课程工程](https://gitee.com/xie-cheng-git/achitecture.git)，使用 Spring Boot 2.7.5、Spring MVC、Spring Data JPA。这里演示下单、支付记账、确认或取消、软删除与查单。支付和退款仅修改本地订单状态，不涉及资金、支付网关或退款回调。

## 本机启动

使用 JDK 17 和 Maven 3.9，先在仓库根目录执行下列命令。打包时会运行测试。

```sh
mvn package
java -jar target/AchitectureClass-0.0.1-SNAPSHOT.jar --spring.profiles.active=demo
```

服务监听 `127.0.0.1:8080`，可设置 `ORDER_PORT`。默认使用独立 H2 内存库，退出后数据消失。开启 `demo` 后写入合成数据，顾客编号为 1，门店 1、2 分别有门店商品 1、2。重启可从头复现下方示例。

## 使用订单工作台

带 `demo` 启动后访问 [http://127.0.0.1:8080/demo/](http://127.0.0.1:8080/demo/)。页面与 Java 服务同源，无需前端编译。默认配置与 `mysql` 环境均不挂载页面、脚本、样式或演示商品目录。

1. 切换东店或西店，输入 1 到 999 的整数数量，点「创建订单」。商品和标价来自演示库，页面显示按当前标价估算的金额。
2. 选择订单或点「查明细」，单独拉取明细并显示来源表、编号和数量。未支付时可支付记账或软删除。已支付时可确认，或取消并记录退款状态。
3. 想验证竞争写入，请对新订单点「并发两次支付」。再对已支付订单点「并发确认与取消」。浏览器并发发出两个 POST，等两次请求都结束后重新按店查询。预期每组各有一个 200 和一个 409，确认与取消的胜者取决于数据库实际执行顺序。
4. 选择已取消订单再确认，查看冲突提示与回查状态。展开操作记录可查看请求体和响应。记录保留在当前页面，刷新后订单从后端重读。

`GET /demo/catalog` 仅读取两条演示商品和顾客编号。每次写入前页面先确认服务仍为同一个演示实例，避免重启后误操作复用编号的订单。该检查无法代替身份认证。所有状态变更沿用课程订单接口，仅限本机合成数据，操作不会触发真实资金划转。

## 复现取消后再次确认

在另一个终端按顺序运行。订单创建成功会返回文本 `订单创建成功，订单ID: 1`。若不是首次运行，请换成实际订单编号。

```sh
base=http://127.0.0.1:8080
curl -X POST "$base/order/create" -H 'Content-Type: application/json' -d '{"customerId":1,"shopId":1,"items":[{"shopItemId":1,"quantity":2}]}'
curl "$base/order/shop/orders?shopId=1"
curl -X POST "$base/lineItem/getLineItemsInfoForOrder?orderId=1"
curl -X POST "$base/order/payorder?orderId=1"
curl -X POST "$base/order/cancelOrder?orderId=1"
curl -i -X POST "$base/order/confirmOrder?orderId=1"
curl "$base/order/shop/orders?shopId=1"
```

支付和取消各返回一次 `true`。随后确认会收到 HTTP 409 和 `{"code":"CONFLICT","message":"当前订单状态不允许此操作"}`。最后查到的状态仍是 2。

## 允许的操作

| 接口（POST，查询参数 orderId） | 操作前 | 成功后 |
| --- | --- | --- |
| /order/payorder | 0 未支付 | 3 已支付 |
| /order/confirmOrder | 3 已支付 | 1 已确认 |
| /order/cancelOrder | 3 已支付 | 2 已取消并记为退款 |
| /order/deleteOrder | 0 未支付 | 软删除，查单时隐藏 |

这些操作保留课程客户端使用的 GET 路径。新客户端请使用 POST，避免浏览器预取触发写操作。数据库在一条 UPDATE 中同时检查订单编号、原状态及删除标记。重复支付、确认与取消竞争、未支付订单的删除与支付竞争都只有一个请求能更新该行。

- 400 表示请求格式或参数非法。编号和数量要求正整数。兼容只传 `customerId` 和 `shopId` 的旧请求，此时订单没有明细。若传 `items`，必须是非空数组，每个门店商品只出现一次。
- 404 表示实体不存在、已删除或门店商品不属于该店。
- 409 表示状态冲突或商品不可用。创建使用事务，任一明细不合法时整单失败。

## 查询与数据范围

GET `/order/shop/orders?shopId=1` 按订单编号升序返回该店有效订单，含顾客编号、门店编号、状态、时间与 `orderDetails`，不会展开顾客账户。POST `/lineItem/getLineItemsInfoForOrder?orderId=1` 单独返回该单的明细数组。

明细用 `source` 和 `id` 共同标识。新订单写入 `order_detail`，返回商品编号、名称、当前标价与数量。价格沿用商品表字符串，未保存成交时的价格快照。旧 `line_item` 仅记录数量，缺少商品关联时商品字段返回 null。数量同时提供 `quantity` 和兼容字段 `num`。

## 验证和部署边界

`mvn test` 在内存库运行订单测试，覆盖旧格式、非法输入、跨店校验、终态保护和并发写入。可查看 [OrderLifecycleTest](src/test/java/com/example/cxy/achitectureclass/OrderLifecycleTest.java)。

课程登录接口未提供订单访问授权，按门店筛选也无法验证调用者身份。请仅在本机使用合成数据。若要另行验证 MySQL，请使用独立测试库，预先建好匹配实体的表，单独激活 `mysql` 并从环境传入 `ORDER_DB_URL`、`ORDER_DB_USER`、`ORDER_DB_PASSWORD`。此配置只校验表结构，业务请求仍会写入数据。当前测试覆盖 H2 的 MySQL 兼容模式，尚未验证 MySQL 实例。
