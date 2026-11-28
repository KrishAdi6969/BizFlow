package com.bizflow.bizflow.dto;

import java.util.List;

/** One page of picker options; {@code hasMore} says whether another page exists. */
public record ItemOptionPage(List<ItemOption> items, boolean hasMore) {
}
