package com.example.cxy.achitectureclass.dao;

import com.example.cxy.achitectureclass.common.dao.LogicDAO;
import com.example.cxy.achitectureclass.entity.Order;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import java.util.List;

public interface OrderDao extends LogicDAO<Order, Long> {
    @EntityGraph(attributePaths = {"orderDetails", "orderDetails.item"})
    List<Order> findDistinctByShopIdAndIsDeletedOrderByIdAsc(Long shopId, Integer deleted);

    // The database checks the prior state in the same statement that updates it.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE orders SET state=?3, update_time=CURRENT_TIMESTAMP " +
            "WHERE id=?1 AND state=?2 AND is_deleted=0", nativeQuery = true)
    int transition(long id, int expected, int target);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE orders SET is_deleted=1, deleted_time=CURRENT_TIMESTAMP, " +
            "update_time=CURRENT_TIMESTAMP WHERE id=?1 AND state=0 AND is_deleted=0", nativeQuery = true)
    int deleteUnpaid(long id);
}
