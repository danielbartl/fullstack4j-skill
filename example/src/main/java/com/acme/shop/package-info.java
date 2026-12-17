/// # Shop
/// > Take customers' orders, bill them and ship them.
///
/// ## Components
/// - `billing` listens to `ordering`'s `OrderShipped`; `ordering` knows no other component.
/// - The root links to each component's pages by their paths, and uses nothing else in them.
///
/// ## Ubiquitous language
/// - Order — what a customer asked for, line by line. Owned by `ordering`.
/// - Invoice — what a shipped order is billed with. Owned by `billing`.
///
/// ## Stack
/// - fullstack4j · base package `com.acme.shop`
package com.acme.shop;
