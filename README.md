# 🚀 High-Throughput API Simulation System

A Java console application that demonstrates handling **10,000+ concurrent API requests** efficiently using **Object Pooling** and **Multithreading**. The system benchmarks pooled vs. non-pooled approaches side-by-side to show real-world performance and memory benefits.

---

## 📋 Table of Contents

- [Overview](#overview)
- [Architecture](#architecture)
- [Class Structure](#class-structure)
- [How It Works](#how-it-works)
- [Getting Started](#getting-started)
- [Configuration](#configuration)
- [Sample Output](#sample-output)
- [Performance Results](#performance-results)
- [Key Concepts](#key-concepts)

---

## Overview

In high-throughput backend systems, creating a new resource (DB connection, HTTP client, serializer) for every incoming request is expensive. **Object Pooling** solves this by pre-creating a fixed set of reusable objects and lending them out on demand.

This project simulates that pattern:

| Approach | Objects Created | Strategy |
|---|---|---|
| **With Pooling** | 50 (reused 200x each) | Borrow → use → return |
| **Without Pooling** | 10,000 (one per request) | Create → use → discard (GC collects) |

---

## Architecture

```
┌─────────────────────────────────────────────────────┐
│                  ApiSimulation (Main)                │
│         Orchestrates benchmarks & reporting          │
├─────────────────────────────────────────────────────┤
│                                                     │
│   ┌─────────────┐       ┌──────────────────────┐    │
│   │ ObjectPool  │◄─────►│   RequestTask (x N)  │    │
│   │             │       │   implements Runnable │    │
│   │ ┌─────────┐ │       └──────────────────────┘    │
│   │ │ OBJ-001 │ │                │                  │
│   │ │ OBJ-002 │ │                ▼                  │
│   │ │ OBJ-003 │ │       ┌──────────────────────┐    │
│   │ │  ...    │ │       │   ExecutorService     │    │
│   │ │ OBJ-050 │ │       │  (100 worker threads) │    │
│   │ └─────────┘ │       └──────────────────────┘    │
│   └─────────────┘                                   │
│                                                     │
└─────────────────────────────────────────────────────┘
```

---

## Class Structure

```
Fiserv/
├── ApiSimulation.java      # Main class — runs both benchmarks, prints comparison
├── ObjectPool.java         # Thread-safe pool with BlockingQueue
├── RequestTask.java        # Runnable task — borrows, processes, returns
├── ReusableObject.java     # Pooled resource with simulated init cost
└── README.md
```

### `ReusableObject.java`
Represents an expensive-to-create resource (e.g., DB connection, HTTP client). Each object has a unique ID (`OBJ-001`, `OBJ-002`, ...) for tracking reuse. The constructor includes a **simulated 10ms initialization cost** to model real-world resource setup.

### `ObjectPool.java`
Thread-safe pool built on `LinkedBlockingQueue`. Key methods:
- **`getObject()`** — Borrows an object. Blocks the calling thread if the pool is empty (natural backpressure).
- **`releaseObject(obj)`** — Returns an object for reuse.
- Tracks total borrow count using `AtomicInteger` for lock-free statistics.

### `RequestTask.java`
Implements `Runnable` so it can be submitted to an `ExecutorService`. Each task:
1. Borrows an object from the pool
2. Simulates processing (5ms)
3. Returns the object to the pool (in a `finally` block to guarantee return)

### `ApiSimulation.java`
Entry point that:
1. Runs **Benchmark 1** — 10,000 requests WITH object pooling
2. Runs **Benchmark 2** — 10,000 requests WITHOUT pooling (new object per request)
3. Prints a formatted comparison report with timing, speedup factor, and memory savings

---

## How It Works

### With Object Pooling
```
Thread-1  ──► getObject() ──► [OBJ-007] ──► process ──► releaseObject() ──► pool
Thread-2  ──► getObject() ──► [OBJ-003] ──► process ──► releaseObject() ──► pool
Thread-3  ──► getObject() ──► (waits...) ◄── OBJ-007 returned ──► process ──► ...
```
50 objects handle all 10,000 requests. Each object is reused ~200 times.

### Without Object Pooling
```
Thread-1  ──► new ReusableObject(1) ──► process ──► (discarded, GC collects)
Thread-2  ──► new ReusableObject(2) ──► process ──► (discarded, GC collects)
...
Thread-N  ──► new ReusableObject(N) ──► process ──► (discarded, GC collects)
```
10,000 objects created and garbage collected. Each initialization costs 10ms.

---

## Getting Started

### Prerequisites
- **Java JDK 8+** (uses `java.util.concurrent`, `java.time`)

### Compile
```bash
javac *.java
```

### Run
```bash
java ApiSimulation
```

The program takes approximately **3–5 seconds** to complete both benchmarks and print results.

---

## Configuration

All tunable parameters are constants in `ApiSimulation.java`:

| Parameter | Default | Description |
|---|---|---|
| `TOTAL_REQUESTS` | `10,000` | Number of API requests to simulate |
| `POOL_SIZE` | `50` | Number of reusable objects in the pool |
| `THREAD_POOL_SIZE` | `100` | Worker threads in the `ExecutorService` |
| `VERBOSE_LIMIT` | `30` | Print detailed logs for first N requests |

You can also adjust the initialization cost in `ReusableObject.java`:
```java
Thread.sleep(10); // Change this to simulate heavier/lighter resources
```

---

## Sample Output

```
  ╔══════════════════════════════════════════════════════════╗
  ║     HIGH-THROUGHPUT API SIMULATION SYSTEM               ║
  ║     Object Pooling + Multithreading Demo                ║
  ╚══════════════════════════════════════════════════════════╝

  Configuration:
    Total Requests   : 10,000
    Object Pool Size : 50
    Thread Pool Size : 100

  ┌──────────────────────────────────────────────────────────┐
  │  BENCHMARK 1: WITH OBJECT POOLING
  └──────────────────────────────────────────────────────────┘
  [Pool] Initialized with 50 reusable objects
  Start Time: 2026-04-30 19:15:03.210
  Submitting 10,000 requests...

  [Request #00001] Using OBJ-003  | Thread: pool-1-thread-1
  [Request #00002] Using OBJ-001  | Thread: pool-1-thread-2
  [Request #00028] Using OBJ-001  | Thread: pool-1-thread-28    ← OBJ-001 reused!
  ...

  End Time   : 2026-04-30 19:15:04.419
  Pool Stats : 50 objects served 10,000 borrows (avg 200 reuses/object)
  ✓ Total Execution Time (WITH pooling): 1,207 ms

  ┌──────────────────────────────────────────────────────────┐
  │  BENCHMARK 2: WITHOUT OBJECT POOLING
  └──────────────────────────────────────────────────────────┘
  ...
  ✗ Total Execution Time (WITHOUT pooling): 1,671 ms

  ╔══════════════════════════════════════════════════════════╗
  ║            PERFORMANCE COMPARISON REPORT                ║
  ╠══════════════════════════════════════════════════════════╣
  ║  WITH Object Pooling    :    1,207 ms                    ║
  ║  WITHOUT Object Pooling :    1,671 ms                    ║
  ╠══════════════════════════════════════════════════════════╣
  ║  Pooling saved           :      464 ms                   ║
  ║  Speedup factor          : 1.38x faster                  ║
  ║  ✓ Object Pooling is FASTER for this workload.           ║
  ╠══════════════════════════════════════════════════════════╣
  ║  Objects created (pooled)     :       50                 ║
  ║  Objects created (no pooling) :   10,000                 ║
  ║  Memory savings (objects)     :    9,950 fewer objects    ║
  ╚══════════════════════════════════════════════════════════╝
```

---

## Performance Results

| Metric | With Pooling | Without Pooling |
|---|---|---|
| **Execution Time** | ~1,207 ms | ~1,671 ms |
| **Objects Created** | 50 | 10,000 |
| **Avg Reuses/Object** | 200 | 1 (no reuse) |
| **Speedup** | **1.38x faster** | baseline |
| **Memory Savings** | 9,950 fewer objects | — |

> **Note:** The speedup increases with heavier object initialization costs. For real-world resources (DB connections at ~50-100ms setup), the speedup can be **10x or more**.

---

## Key Concepts

### Object Pooling
A creational design pattern where a set of initialized objects is kept ready for use, rather than allocating and destroying them on demand. Critical for:
- Database connection pools (HikariCP, C3P0)
- Thread pools (`ExecutorService`)
- HTTP client pools (Apache HttpClient)
- Game development (bullet/particle pools)

### Why `BlockingQueue`?
- **Auto-blocking**: Threads wait automatically when pool is empty — no busy-waiting or polling
- **Thread-safe**: No explicit `synchronized` blocks needed
- **Fair ordering**: `LinkedBlockingQueue` provides FIFO access
- **Backpressure**: Naturally limits concurrency to pool size

### Why `ExecutorService`?
- Manages a fixed pool of worker threads (avoids creating 10,000 raw threads)
- Reuses threads across tasks (thread creation is expensive)
- Provides graceful shutdown with `awaitTermination()`
- Built-in work queue for pending tasks

---

## License

This project is for educational and demonstration purposes.
