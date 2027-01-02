# Chapter 16 · Kafka, consumer lag and retries

**The ticket** — Foundry says an order shipped. Audit has the complete history, but the shipping worker has only recorded `NEW`. A teammate wants to publish the events again. What evidence should you check first?

An [Omaha Associate Project Engineer posting from Union Pacific](https://up.jobs/job/Omaha-Associate-Project-Engineer-NE-68000/1455223300/) lists Spring Boot, Kubernetes, Helm and Kafka together. Our example uses those technologies for practice. The exercise is independent of any particular internship assignment.

## 1. Run the investigation

The local kind cluster already has a separate Helm release called `events`. Start in the Foundry repository root in PowerShell 7.3 or newer. See section 6 for a fresh installation or a restarted cluster.

```powershell
.\kafka\Invoke-OrderLab.ps1 -PauseSeconds 10
```

The [launcher](../kafka/Invoke-OrderLab.ps1) opens a temporary loopback connection to the broker, runs an opt-in Spring test, then closes the connection. During the pause it asks Kafka for the real consumer offsets. Omit the pause for a faster run. When Kafka reports that shipping has no active members during the pause, that is the intended failure.

The [exercise](../backend/src/test/java/com/foundry/backend/OrderKafkaLab.java) creates an available item and calls the same [OrderService](../backend/src/main/java/com/foundry/backend/service/OrderService.java) as the web app. It uses a private in-memory H2 database. Only the exercise publishes these events. Placing an order in your browser does not publish to Kafka. The running `shop` release, MariaDB orders and inventory are independent of this test.

**Watch for three things** — All four events for this order go to one partition. Audit catches up while shipping is offline. Shipping receives the same event twice but saves its result once.

## 2. Follow one event

A regular HTTP call asks another service to do something and usually waits for a response. An event describes something that happened. The producer in our exercise waits for Kafka to acknowledge the write. Each downstream consumer can process it later.

```text
Foundry OrderService  →  lab producer  →  foundry.orders.v1
                                              │
                           ┌──────────────────┴────────────────┐
                           ▼                                   ▼
                    shipping group                         audit group
                  saves an inbox row                 verifies every transition
```

The original order went through the state transitions allowed by [Order.java](../backend/src/main/java/com/foundry/backend/entity/Order.java). Here is an actual record from the first run.

```json
{
  "eventId": "87722dd1-6394-468c-b56c-7348d7dca3d8",
  "orderNumber": "LAB-CF1B8C98",
  "status": "READY_TO_SHIP"
}
```

| Term | What it means here |
|---|---|
| Broker | The Kafka server storing records. One local process also handles KRaft controller duties. |
| Topic | A named stream, `foundry.orders.v1`. Reading an event leaves it available for other consumers within the retention period. |
| Partition | An ordered log within a topic. There are three. Kafka orders records within a partition. |
| Key | We send the order number as the key. With the same partition count and default keyed partitioning, one order’s transitions stay together. |
| Offset | A record’s position within its partition. Different partitions can both have offset 2. |
| Consumer group | Workers sharing a subscription and progress. Shipping and audit have separate group IDs, so each reads all four records. |
| Committed offset | Where that group should resume in that partition. After processing offset 0, the worker commits 1. |

Each run gets fresh group IDs and initializes them at the end of existing data. The two groups see the new order. Their committed offsets determine where they resume after a restart. Older lab groups remain idle and can accumulate lag as later exercises publish more records. Inspect the two names printed for the current run.

Read [Apache Kafka’s introduction](https://kafka.apache.org/intro/) and the [Java consumer guide](https://kafka.apache.org/44/javadoc/org/apache/kafka/clients/consumer/KafkaConsumer.html) for the underlying model.

## 3. Do the offset math

The first run wrote four events to partition 1. Its end offset became 4. The next run used a different key and landed on partition 0. Your numbers can differ.

```text
Offset           0            1                2               3          4
Record          NEW      IN_PROGRESS     READY_TO_SHIP      SHIPPED      end
                              ↑                                           ↑
                   Shipping resumes here                        Audit resumes here
```

**Consumer lag = log end offset − group’s committed offset**, calculated per partition. Here that difference matches the number of uncommitted records. It measures offset distance. Use timestamps to measure elapsed time. Compacted logs and transactional records can complicate the record count.

| First run, partition 1 | Committed | End | Lag |
|---|---:|---:|---:|
| Audit after reading all four | 4 | 4 | 0 |
| Shipping offline after `NEW` | 1 | 4 | 3 |
| Shipping stops after writing `READY_TO_SHIP` | 2 | 4 | 2 |
| Shipping finishes recovery | 4 | 4 | 0 |

**Decision** — The events arrived at Kafka and audit read them. Inspect the shipping worker and its downstream dependencies before resending anything. In our run the worker was deliberately stopped. Restarting it with the same group ID recovered the backlog.

A growing lag can also mean slow database writes, a broken record blocking progress or production exceeding processing capacity. Compare lag over time, incoming rate, consumer logs and downstream health. With three partitions, at most three workers in a regular consumer group can actively read that topic at once. If one key dominates one partition, additional workers may sit idle.

## 4. Why four events produced five deliveries

1. Shipping processed offsets 0 and 1 and committed 2.
2. It read offset 2 and wrote `READY_TO_SHIP` into its inbox. We stopped the consumer before it could commit 3. The H2 database stayed alive.
3. The replacement consumer used the same group ID. Kafka resumed from 2.
4. The inbox already contained the event ID as a primary key. The duplicate insert was rejected. The consumer recognized this replay and committed 3.
5. It saved `SHIPPED` at offset 3 and committed 4. The test verified **four distinct rows from five deliveries**.

This is **at-least-once processing**. Handling the same logical event twice has the same stored outcome as handling it once. That property is **idempotency**. The unique event ID identifies one transition. The order number groups several different transitions, so using it alone for deduplication would discard legitimate updates.

The producer also enables idempotence for its own send retries. That setting cannot deduplicate a downstream database operation. This exercise protects one inbox insert. A production worker that updates inventory must record the event ID and apply the inventory change atomically. External services may need their own idempotency keys.

There is a separate failure window between the order transaction and the lab producer’s send. A production design may use a [transactional outbox](https://microservices.io/patterns/data/transactional-outbox.html) to save the event and the order together, then publish from a relay. The live API has no outbox in this lesson.

## 5. Inspect the broker yourself

Load the same local cluster flags used in Chapter 14. Run these commands in one PowerShell window. The first command starts with a dot and a space.

```powershell
. .\helm\Use-Lab.ps1
& $helm list @h
kubectl @shop get pods
kubectl @shop exec deployment/events-kafka -- /opt/kafka/bin/kafka-topics.sh `
    --bootstrap-server 127.0.0.1:19092 --describe --topic foundry.orders.v1
```

Inspect the group printed by your run. Replace the sample suffix if needed. A finished test has no active consumers. Its stored offsets remain visible.

```powershell
kubectl @shop exec deployment/events-kafka -- /opt/kafka/bin/kafka-consumer-groups.sh `
    --bootstrap-server 127.0.0.1:19092 --describe --group shipping-cf1b8c98
```

Read the original events directly, without moving the shipping group's offsets. For a later run, replace the partition and starting offset with those on its first `Sent` line. If the Pod was replaced or the records expired, run the exercise again first.

```powershell
kubectl @shop exec deployment/events-kafka -- /opt/kafka/bin/kafka-console-consumer.sh `
    --bootstrap-server 127.0.0.1:19092 --topic foundry.orders.v1 `
    --partition 1 --offset 0 --max-messages 4 --timeout-ms 5000 `
    --formatter-property print.key=true --formatter-property print.offset=true
```

See [Kafka operations](https://kafka.apache.org/44/operations/basic-kafka-operations/) for the group commands. At work, confirm the cluster, topic, group, owner and impact before changing any offsets. Jumping to the end can silently skip work.

## 6. Setup and limits

On a new checkout, follow [Chapter 13](13-kubernetes.md#6-start-or-resume-the-lab) and [Chapter 14](14-helm.md#6-open-or-resume-the-lab) first. If the node was stopped, resume it with `.\k8s\Start-Lab.ps1`. Then run the [Kafka installer](../kafka/Start-Lab.ps1).

```powershell
.\kafka\Start-Lab.ps1
.\kafka\Invoke-OrderLab.ps1 -PauseSeconds 10
```

The installer checks the local Helm chart, installs `events` if missing and ensures the topic exists. [Apache Kafka 4.4.0](https://kafka.apache.org/quickstart/) runs as one [combined broker and KRaft controller](https://kafka.apache.org/44/operations/kraft/) with replication factor one. The [chart](../kafka/chart/templates/broker.yaml) binds to Pod loopback. The launcher forwards port 19092 only for the exercise. Run one exercise at a time.

The broker has a 24-hour retention setting and temporary Pod storage. Replacing its Pod can erase records and offsets. The H2 inbox survives consumer restarts inside one test and disappears when the test JVM exits. Ordinary Maven verification needs no broker and the Kafka client has test scope.

**Checkpoint** — A group has committed 120 and the partition ends at 150. What is its lag? Which offset will it read next? If the worker already charged a customer for that record before crashing, what would keep the retry from charging them twice?

**[Next chapter](17-terraform.md)** — Terraform. Read an infrastructure plan and identify what would be created, changed or replaced before applying it.
