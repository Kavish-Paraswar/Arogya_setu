package com.arogya.rural.voice;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import java.util.*;

/** Aggregate in SQL; never materialize every historical attempt for a dashboard request. */
@Repository @RequiredArgsConstructor
public class VoiceAggregateQueries {
    private final EntityManager em;
    public <T> long sum(Class<T> type,Specification<T> scope,String field) {
        var b=em.getCriteriaBuilder();var query=b.createQuery(Long.class);var root=query.from(type);
        query.select(b.coalesce(b.sum(b.toLong(root.get(field))),0L)).where(scope.toPredicate(root,query,b));
        return em.createQuery(query).getSingleResult();
    }
    public <T> Map<String,Long> counts(Class<T> type,Specification<T> scope,String field) {
        var b=em.getCriteriaBuilder();var query=b.createTupleQuery();var root=query.from(type);
        query.multiselect(root.get(field),b.count(root)).where(b.and(scope.toPredicate(root,query,b),b.isNotNull(root.get(field)))).groupBy(root.get(field));
        Map<String,Long> result=new TreeMap<>();
        for(Tuple row:em.createQuery(query).getResultList()) result.put(String.valueOf(row.get(0)),((Number)row.get(1)).longValue());
        return result;
    }
}
