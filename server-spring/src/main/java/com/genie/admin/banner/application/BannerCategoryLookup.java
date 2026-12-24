package com.genie.admin.banner.application;

import java.util.Collection;
import java.util.Map;

/**
 * Tra danh mục cho banner {@code CATEGORY_TOP} (plan banner B03.02). Cài ở {@link BannerCategoryLookupImpl} bằng
 * {@code CategoryFacade}: để {@code catalog} cài thì {@code catalog → admin} tạo vòng.
 */
public interface BannerCategoryLookup {

    boolean exists(long categoryId);

    /** Tên hiển thị theo id (thiếu id nào thì bỏ qua). */
    Map<Long, String> namesOf(Collection<Long> categoryIds);
}
