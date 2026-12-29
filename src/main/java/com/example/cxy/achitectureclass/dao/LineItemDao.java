package com.example.cxy.achitectureclass.dao;

import com.example.cxy.achitectureclass.common.dao.LogicDAO;
import com.example.cxy.achitectureclass.entity.LineItem;
import java.util.Collection;
import java.util.List;

public interface LineItemDao extends LogicDAO<LineItem, Long> {
    List<LineItem> findByOrderIdInAndIsDeletedOrderByIdAsc(Collection<Long> ids, Integer deleted);
}
