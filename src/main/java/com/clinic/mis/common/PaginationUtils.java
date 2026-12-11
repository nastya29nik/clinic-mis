package com.clinic.mis.common;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class PaginationUtils {

    private PaginationUtils() {
    }

    public static Pageable withStableIdSort(Pageable pageable) {
        if (pageable.isUnpaged()) {
            return pageable;
        }
        Sort sort = pageable.getSort();
        if (sort.getOrderFor("id") != null) {
            return pageable;
        }
        Sort stableSort = sort.isSorted()
                ? sort.and(Sort.by(Sort.Direction.ASC, "id"))
                : Sort.by(Sort.Direction.ASC, "id");
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), stableSort);
    }
}
