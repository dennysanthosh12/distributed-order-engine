package com.orderengine.contracts.events;

public final class KafkaTopics {

    private KafkaTopics() {
    }

    public static final String ORDER_COMMANDS = "order.commands";
    public static final String ORDER_EVENTS = "order.events";
    public static final String INVENTORY_EVENTS = "inventory.events";
    public static final String PAYMENT_EVENTS = "payment.events";
    public static final String DEAD_LETTER_EVENTS = "dead-letter.events";
}