package com.seedkeepers.catalogservice.lot;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Table;

@Table("lot")
public record Lot(@Id Long id, String variety, int packets, @Version Integer version) {
}