package com.foundry.backend;

import com.foundry.backend.dto.CreateOrderRequest;
import com.foundry.backend.dto.OrderResponse;
import com.foundry.backend.entity.OrderStatus;
import com.foundry.backend.entity.PhysicalItem;
import com.foundry.backend.entity.PhysicalItemStatus;
import com.foundry.backend.entity.ProductDesign;
import com.foundry.backend.repository.PhysicalItemRepository;
import com.foundry.backend.repository.ProductDesignRepository;
import com.foundry.backend.repository.ProductFinishRepository;
import com.foundry.backend.repository.ProductSizeRepository;
import com.foundry.backend.service.OrderService;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static com.foundry.backend.entity.OrderStatus.*;
import static org.assertj.core.api.Assertions.assertThat;

// Explicitly selected by kafka/Invoke-OrderLab.ps1. The ordinary build needs no broker.
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:order_lab;MODE=MariaDB;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "logging.level.org.apache.kafka=WARN"
})
class OrderKafkaLab {
    private static final String BROKER = "127.0.0.1:19092";
    private static final String TOPIC = "foundry.orders.v1";
    private final JsonMapper json = JsonMapper.builder().build();
    private final String run = UUID.randomUUID().toString().substring(0, 8);
    private final String shipping = "shipping-" + run;
    private final String audit = "audit-" + run;

    record OrderEvent(String eventId, String orderNumber, OrderStatus status) {}

    @Autowired OrderService orders;
    @Autowired PhysicalItemRepository items;
    @Autowired ProductDesignRepository designs;
    @Autowired ProductSizeRepository sizes;
    @Autowired ProductFinishRepository finishes;
    @Autowired JdbcTemplate db;

    @Test
    void recoverShippingWithoutRecordingTheSameEventTwice() throws Exception {
        db.execute("create table shipping_inbox (event_id varchar(36) primary key, order_number varchar(40), state varchar(30))");
        try (var admin = Admin.create(Map.of("bootstrap.servers", BROKER));
             var producer = new KafkaProducer<String, String>(
                     Map.of("bootstrap.servers", BROKER, "acks", "all", "enable.idempotence", true),
                     new StringSerializer(), new StringSerializer());
             var auditor = consumer(audit)) {
            System.out.printf("[LAB] Groups %s and %s%n", shipping, audit);
            // New groups begin at the end of existing lab data. Never reset another run's offsets.
            initialize(auditor);
            OrderResponse order;
            TopicPartition partition;
            try (var worker = consumer(shipping)) {
                initialize(worker);
                order = orders.createOrder(new CreateOrderRequest("LAB-" + run, "DIRECT", List.of(availableItem())));
                partition = publish(producer, order);
                assertThat(recordDelivery(read(worker, NEW))).isTrue();
                worker.commitSync();
            }

            // Shipping is offline. Continue through real, validated Foundry transitions.
            for (var state : List.of(IN_PROGRESS, READY_TO_SHIP, SHIPPED)) {
                assertThat(publish(producer, orders.updateOrderStatus(order.id(), state))).isEqualTo(partition);
            }
            for (var state : List.of(NEW, IN_PROGRESS, READY_TO_SHIP, SHIPPED)) {
                assertThat(read(auditor, state).key()).isEqualTo(order.orderNumber());
                auditor.commitSync();
            }
            lag(admin, partition, audit, 0);
            lag(admin, partition, shipping, 3);
            int pause = Integer.getInteger("lab.pauseSeconds", 0);
            if (pause > 0) {
                System.out.printf("[LAB] Shipping stopped for %d seconds. Inspect the groups now.%n", pause);
                TimeUnit.SECONDS.sleep(pause);
            }

            ConsumerRecord<String, String> interrupted;
            try (var worker = consumer(shipping)) {
                assertThat(recordDelivery(read(worker, IN_PROGRESS))).isTrue();
                worker.commitSync();
                interrupted = read(worker, READY_TO_SHIP);
                assertThat(recordDelivery(interrupted)).isTrue();
                System.out.println("[LAB] Stopped after the READY_TO_SHIP write and before the offset commit.");
                // Auto-commit is disabled. Closing now leaves this offset uncommitted.
            }
            lag(admin, partition, shipping, 2);
            try (var worker = consumer(shipping)) {
                var replay = read(worker, READY_TO_SHIP);
                assertThat(replay.offset()).isEqualTo(interrupted.offset());
                assertThat(replay.value()).isEqualTo(interrupted.value());
                assertThat(recordDelivery(replay)).isFalse();
                worker.commitSync();
                assertThat(recordDelivery(read(worker, SHIPPED))).isTrue();
                worker.commitSync();
            }
            lag(admin, partition, shipping, 0);
            assertThat(db.queryForList("select state from shipping_inbox where order_number = ?", String.class,
                    order.orderNumber())).containsExactlyInAnyOrder("NEW", "IN_PROGRESS", "READY_TO_SHIP", "SHIPPED");
            System.out.println("[LAB] Verified 4 events, 5 shipping deliveries, 4 distinct inbox rows.");
        }
    }

    private long availableItem() {
        var design = designs.saveAndFlush(new ProductDesign("LAB", "Practice model", null));
        var item = new PhysicalItem(design, sizes.findBySizeInches(10).orElseThrow(),
                finishes.findByCode("WHT").orElseThrow(), "LAB-10-WHT-0001", BigDecimal.TEN);
        item.setStatus(PhysicalItemStatus.AVAILABLE);
        return items.saveAndFlush(item).getId();
    }

    private TopicPartition publish(KafkaProducer<String, String> producer, OrderResponse order) throws Exception {
        var event = new OrderEvent(UUID.randomUUID().toString(), order.orderNumber(), order.status());
        var record = new ProducerRecord<>(TOPIC, order.orderNumber(), json.writeValueAsString(event));
        var metadata = producer.send(record).get(15, TimeUnit.SECONDS);
        System.out.printf("[LAB] Sent %s %s partition=%d offset=%d%n",
                record.key(), event.status(), metadata.partition(), metadata.offset());
        return new TopicPartition(TOPIC, metadata.partition());
    }

    private KafkaConsumer<String, String> consumer(String group) {
        var client = new KafkaConsumer<String, String>(Map.of(
                "bootstrap.servers", BROKER, "group.id", group, "enable.auto.commit", false,
                "auto.offset.reset", "latest", "max.poll.records", 1, "default.api.timeout.ms", 20000),
                new StringDeserializer(), new StringDeserializer());
        client.subscribe(List.of(TOPIC));
        return client;
    }

    private void initialize(KafkaConsumer<String, String> client) {
        long deadline = System.nanoTime() + Duration.ofSeconds(25).toNanos();
        while (client.assignment().isEmpty() && System.nanoTime() < deadline) {
            client.poll(Duration.ofMillis(250));
        }
        assertThat(client.assignment()).hasSize(3);
        client.assignment().forEach(client::position);
        client.commitSync();
    }

    private ConsumerRecord<String, String> read(KafkaConsumer<String, String> consumer, OrderStatus expected) {
        long deadline = System.nanoTime() + Duration.ofSeconds(25).toNanos();
        while (System.nanoTime() < deadline) {
            var batch = consumer.poll(Duration.ofMillis(500));
            if (batch.isEmpty()) continue;
            var record = batch.iterator().next();
            var event = json.readValue(record.value(), OrderEvent.class);
            assertThat(record.key()).isEqualTo(event.orderNumber());
            assertThat(event.status()).isEqualTo(expected);
            return record;
        }
        throw new AssertionError("No record received for " + expected);
    }

    private boolean recordDelivery(ConsumerRecord<String, String> record) {
        var event = json.readValue(record.value(), OrderEvent.class);
        try {
            db.update("insert into shipping_inbox (event_id, order_number, state) values (?, ?, ?)",
                    event.eventId(), event.orderNumber(), event.status().name());
            System.out.printf("[LAB] Shipping recorded %s at offset %d%n", event.status(), record.offset());
            return true;
        } catch (DuplicateKeyException duplicate) {
            System.out.printf("[LAB] Shipping ignored duplicate %s at offset %d%n", event.status(), record.offset());
            return false;
        }
    }

    private void lag(Admin admin, TopicPartition partition, String group, long expected) throws Exception {
        long next = admin.listConsumerGroupOffsets(group).partitionsToOffsetAndMetadata()
                .get(10, TimeUnit.SECONDS).get(partition).offset();
        long end = admin.listOffsets(Map.of(partition, OffsetSpec.latest())).all()
                .get(10, TimeUnit.SECONDS).get(partition).offset();
        System.out.printf("[LAB] %s partition=%d committed=%d end=%d lag=%d%n",
                group, partition.partition(), next, end, end - next);
        assertThat(end - next).isEqualTo(expected);
    }
}
