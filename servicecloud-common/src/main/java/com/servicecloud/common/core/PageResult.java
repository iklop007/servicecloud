package com.servicecloud.common.core;

import lombok.Data;

import java.util.List;
import java.util.function.Function;

@Data
public class PageResult<T> {

    private long total;
    private long page;
    private long size;
    private List<T> records;

    public static <T> PageResult<T> of(long total, long page, long size, List<T> records) {
        PageResult<T> r = new PageResult<>();
        r.total = total;
        r.page = page;
        r.size = size;
        r.records = records;
        return r;
    }

    public static <S, T> PageResult<T> of(long total, long page, long size,
                                          List<S> records, Function<S, T> mapper) {
        return of(total, page, size, records.stream().map(mapper).toList());
    }
}
