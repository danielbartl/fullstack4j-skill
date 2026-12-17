package com.acme.shop.ordering.entity;

import org.springframework.modulith.NamedInterface;

/// The one type of ordering that other components see: exposed on its own, so
/// the documents next to it stay hidden.
@NamedInterface("events")
public record OrderShipped(String orderId) {}
