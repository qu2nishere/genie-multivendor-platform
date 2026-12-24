package com.genie.admin.banner.application;

import com.genie.catalog.category.application.CategoryFacade;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Tên và sự tồn tại của danh mục cho banner đầu trang danh mục (plan 2026-12-23 N05.03). */
@Component
class BannerCategoryLookupImpl implements BannerCategoryLookup {

    private final CategoryFacade categories;

    BannerCategoryLookupImpl(CategoryFacade categories) {
        this.categories = categories;
    }

    @Override
    public boolean exists(long categoryId) {
        return !categories.namesOf(List.of(categoryId)).isEmpty();
    }

    @Override
    public Map<Long, String> namesOf(Collection<Long> categoryIds) {
        return categories.namesOf(categoryIds);
    }
}
