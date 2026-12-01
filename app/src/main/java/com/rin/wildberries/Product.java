package com.rin.wildberries;

/** Товар из выдачи Wildberries. */
final class Product {
    long id;
    String name = "";
    String brand = "";
    String supplier = "";
    double rating;
    int feedbacks;
    /** Цена для покупателя, рубли. */
    double price;
    /** Цена без скидки, рубли. */
    double basicPrice;
    boolean inStock = true;
}
