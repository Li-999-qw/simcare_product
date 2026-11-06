package com.simcare.backend.modules.teaching.vo;
import java.util.List;
public class PageResult<T> {
    public final List<T> items;
    public final int page;
    public final int size;
    public final long total;
    public PageResult(List<T> items, int page, int size, long total) {
        this.items = items; this.page = page; this.size = size; this.total = total;
    }
}
