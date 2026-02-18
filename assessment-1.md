# Concurrent Task Queue & Rate Limiter – Technical Assessment 1

## Overview

You are required to design and implement a **concurrent task execution system** using:

- **Java 17**
- **Spring Boot**
- **Spring MVC**

This assessment evaluates your understanding of:

- Concurrency and thread management
- FIFO task queueing
- Thread-safe state transitions
- Task cancellation & interruption
- Backend API correctness under load

---

## Problem Statement

Build a Spring Boot application that executes tasks using a **fixed-size worker thread pool**.

Tasks:
- Are submitted via REST APIs
- Are processed asynchronously
- Take a fixed number of seconds to complete
- Are executed in **FIFO order**
- Can be queried or stopped at any time

---

## Core Concepts

- Worker thread pool size must be **pre-configured**
- Only `N` tasks may run concurrently
- Additional tasks must wait in a FIFO queue
- Request-handling threads must not be blocked by task execution

---

## Task Lifecycle

Each task must have exactly one of the following states:

| State   | Description                          |
| ------- | ------------------------------------ |
| QUEUED  | Accepted but waiting for a worker    |
| RUNNING | Currently executing                  |
| DONE    | Completed successfully               |
| STOPPED | Cancelled before or during execution |

---

## API Specifications

All APIs **must accept request bodies as JSON** and respond with JSON.

---

## 1. Queue Task

### Endpoint
```
POST /queueTask
````

### Request Body
```json
{
  "id": "task-123",
  "task": "example-task",
  "taskParams": {
    "key": "value"
  },
  "time": 5
}
````

### Request Fields
| Field      | Type   | Required | Description               |
| ---------- | ------ | -------- | ------------------------- |
| id         | string | yes      | Unique task identifier    |
| task       | string | yes      | Task name                 |
| taskParams | object | yes      | Task-specific metadata    |
| time       | number | yes      | Execution time in seconds |

---

### Behavior
* Tasks are enqueued in **FIFO order**
* If a worker thread is available:
  * Task starts immediately
* If all workers are busy:
  * Task waits in queue
* The API response is returned **only after**:
  * Task finishes execution → `DONE`
  * Task is stopped → `STOPPED`

### Response (200 OK)
#### When task completes
```json
{
  "id": "task-123",
  "status": "DONE"
}
```

#### When task is stopped (while queued or running)
```json
{
  "id": "task-123",
  "status": "STOPPED"
}
```

---

### Rules

* Duplicate task IDs must be rejected
* Task execution must not block request-handling threads
* Stopped tasks must **not execute**
* A stopped queued task must still unblock the original request

---

## 2. Check Task Status

### Endpoint
```
POST /checkStatus
```

### Request Body
```json
{
  "id": "task-123"
}
```

### Behavior
* Responds immediately
* Does not block or wait
* Must reflect the **current state** of the task

### Response (200 OK)
```json
{
  "id": "task-123",
  "status": "QUEUED | RUNNING | DONE"
}
```

### Notes
* If the task ID is unknown or already completed, return `DONE`

---

## 3. Stop Task
### Endpoint
```
POST /stopTask
```

### Request Body
```json
{
  "id": "task-123"
}
```

### Behavior
| Current Task State | Action                              |
| ------------------ | ----------------------------------- |
| QUEUED             | Remove from queue                   |
| RUNNING            | Interrupt execution and free worker |
| DONE               | No operation                        |

* If the task was queued or running:
  * It must transition to `STOPPED`
  * Worker thread (if any) must be freed
* If the original `queueTask` call is still pending:
  * It must respond with `STOPPED`

### Response (200 OK)
```json
{
  "id": "task-123",
  "status": "STOPPED"
}
```

---

## Concurrency Requirements
* Worker pool size must be configurable (e.g. application config)
* FIFO ordering must be preserved
* Task state transitions must be **thread-safe**
* No race conditions under concurrent API calls
* Tasks must handle interruption correctly

---

## Deliverables

1. Spring Boot application source code
2. `README.md` containing:
   * High-level architecture
   * Threading model explanation
   * Configuration showing worker thread count
   * Assumptions and trade-offs

---

## Notes

This assessment focuses on **backend engineering fundamentals**:
threading, correctness, and robustness under concurrent usage.

Simple, well-structured designs are preferred over over-engineered ones.

Good luck!
