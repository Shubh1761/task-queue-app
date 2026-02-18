# Task Queue API - Sample Inputs & Outputs for Interview Demo

This document contains ready-to-use examples for demonstrating all three APIs during an interview.

---

## API 1: POST /queueTask

**Purpose:** Queue a task for execution. Response is returned only after task finishes (DONE) or is stopped (STOPPED).

**Base URL:** `http://localhost:8080/queueTask`

---

### Example 1: Basic Task (3 seconds)

**Request:**
```bash
POST http://localhost:8080/queueTask
Content-Type: application/json
```

```json
{
  "id": "task-1",
  "task": "process-data",
  "taskParams": {
    "fileName": "data.csv",
    "format": "csv"
  },
  "time": 3
}
```

**Response (after 3 seconds):**
```json
{
  "id": "task-1",
  "status": "DONE"
}
```

---

### Example 2: Longer Task (10 seconds)

**Request:**
```bash
POST http://localhost:8080/queueTask
Content-Type: application/json
```

```json
{
  "id": "task-2",
  "task": "heavy-computation",
  "taskParams": {
    "iterations": 1000,
    "algorithm": "merge-sort"
  },
  "time": 10
}
```

**Response (after 10 seconds, or STOPPED if cancelled):**
```json
{
  "id": "task-2",
  "status": "DONE"
}
```

---

### Example 3: Duplicate ID (Should Fail with 409)

**Request:**
```bash
POST http://localhost:8080/queueTask
Content-Type: application/json
```

```json
{
  "id": "task-1",
  "task": "another-task",
  "taskParams": {},
  "time": 5
}
```

**Response (immediate error):**
```json
HTTP 409 Conflict

{
  "error": "Duplicate task id: task-1"
}
```

---

## API 2: POST /checkStatus

**Purpose:** Check the current status of a task. Returns immediately without waiting.

**Base URL:** `http://localhost:8080/checkStatus`

---

### Example 1: Check Status While Task is QUEUED

**Request:**
```bash
POST http://localhost:8080/checkStatus
Content-Type: application/json
```

```json
{
  "id": "task-1"
}
```

**Response (immediate):**
```json
{
  "id": "task-1",
  "status": "QUEUED"
}
```

---

### Example 2: Check Status While Task is RUNNING

**Request:**
```bash
POST http://localhost:8080/checkStatus
Content-Type: application/json
```

```json
{
  "id": "task-1"
}
```

**Response (immediate):**
```json
{
  "id": "task-1",
  "status": "RUNNING"
}
```

---

### Example 3: Check Status After Task is DONE

**Request:**
```bash
POST http://localhost:8080/checkStatus
Content-Type: application/json
```

```json
{
  "id": "task-1"
}
```

**Response (immediate):**
```json
{
  "id": "task-1",
  "status": "DONE"
}
```

---

### Example 4: Check Status for Unknown Task ID

**Request:**
```bash
POST http://localhost:8080/checkStatus
Content-Type: application/json
```

```json
{
  "id": "never-existed-123"
}
```

**Response (immediate):**
```json
{
  "id": "never-existed-123",
  "status": "DONE"
}
```

**Note:** Per API specification, unknown task IDs return DONE status.

---

## API 3: POST /stopTask

**Purpose:** Stop/cancel a task. Works for both QUEUED and RUNNING tasks. Returns immediately.

**Base URL:** `http://localhost:8080/stopTask`

---

### Example 1: Stop a QUEUED Task

**Request:**
```bash
POST http://localhost:8080/stopTask
Content-Type: application/json
```

```json
{
  "id": "task-1"
}
```

**Response (immediate):**
```json
{
  "id": "task-1",
  "status": "STOPPED"
}
```

**Note:** The original `/queueTask` request (if still waiting) will also return `STOPPED`.

---

### Example 2: Stop a RUNNING Task

**Request:**
```bash
POST http://localhost:8080/stopTask
Content-Type: application/json
```

```json
{
  "id": "task-2"
}
```

**Response (immediate):**
```json
{
  "id": "task-2",
  "status": "STOPPED"
}
```

**Note:** The worker thread running this task will be interrupted and stop early. The original `/queueTask` request will also return `STOPPED`.

---

### Example 3: Stop a Task That's Already DONE

**Request:**
```bash
POST http://localhost:8080/stopTask
Content-Type: application/json
```

```json
{
  "id": "task-1"
}
```

**Response (immediate):**
```json
{
  "id": "task-1",
  "status": "STOPPED"
}
```

**Note:** No operation needed (task already finished), but API still returns STOPPED.

---

## Complete Demo Scenario (Step-by-Step)

Use this sequence to demonstrate the full functionality:

### Step 1: Queue 3 Tasks (All Can Run in Parallel if 4 Workers)

**Request 1:**
```json
POST /queueTask
{
  "id": "task-1",
  "task": "task-a",
  "taskParams": {},
  "time": 5
}
```

**Request 2:**
```json
POST /queueTask
{
  "id": "task-2",
  "task": "task-b",
  "taskParams": {},
  "time": 5
}
```

**Request 3:**
```json
POST /queueTask
{
  "id": "task-3",
  "task": "task-c",
  "taskParams": {},
  "time": 5
}
```

**Result:** All 3 will run in parallel (if you have 4 workers configured).

---

### Step 2: Queue 2 More Tasks (Will Wait in Queue)

**Request 4:**
```json
POST /queueTask
{
  "id": "task-4",
  "task": "task-d",
  "taskParams": {},
  "time": 5
}
```

**Request 5:**
```json
POST /queueTask
{
  "id": "task-5",
  "task": "task-e",
  "taskParams": {},
  "time": 5
}
```

**Result:** These wait in the FIFO queue until a worker becomes free.

---

### Step 3: Check Status of Queued Task

**Request:**
```json
POST /checkStatus
{
  "id": "task-4"
}
```

**Response:**
```json
{
  "id": "task-4",
  "status": "QUEUED"
}
```

---

### Step 4: Stop a Queued Task

**Request:**
```json
POST /stopTask
{
  "id": "task-4"
}
```

**Response:**
```json
{
  "id": "task-4",
  "status": "STOPPED"
}
```

**Note:** The original `/queueTask` request for task-4 will also return `STOPPED`.

---

### Step 5: Check Status of Running Task

**Request:**
```json
POST /checkStatus
{
  "id": "task-1"
}
```

**Response (if still running):**
```json
{
  "id": "task-1",
  "status": "RUNNING"
}
```

---

### Step 6: Stop a Running Task

**Request:**
```json
POST /stopTask
{
  "id": "task-1"
}
```

**Response:**
```json
{
  "id": "task-1",
  "status": "STOPPED"
}
```

**Note:** Task stops immediately (worker thread is interrupted).

---

## Browser Console Examples (For Live Demo)

Open browser console at `http://localhost:8080` and run these:

### Queue a Task:
```javascript
fetch('http://localhost:8080/queueTask', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({
    id: 'demo-task-1',
    task: 'demo',
    taskParams: { key: 'value' },
    time: 3
  })
}).then(r => r.json()).then(console.log);
```

### Check Status:
```javascript
fetch('http://localhost:8080/checkStatus', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ id: 'demo-task-1' })
}).then(r => r.json()).then(console.log);
```

### Stop Task:
```javascript
fetch('http://localhost:8080/stopTask', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ id: 'demo-task-1' })
}).then(r => r.json()).then(console.log);
```

---

## PowerShell Examples (For Windows)

### Queue a Task:
```powershell
$body = @{ id = "task-1"; task = "test"; taskParams = @{}; time = 3 } | ConvertTo-Json
Invoke-RestMethod -Uri "http://localhost:8080/queueTask" -Method Post -ContentType "application/json" -Body $body
```

### Check Status:
```powershell
$body = @{ id = "task-1" } | ConvertTo-Json
Invoke-RestMethod -Uri "http://localhost:8080/checkStatus" -Method Post -ContentType "application/json" -Body $body
```

### Stop Task:
```powershell
$body = @{ id = "task-1" } | ConvertTo-Json
Invoke-RestMethod -Uri "http://localhost:8080/stopTask" -Method Post -ContentType "application/json" -Body $body
```

---

## Quick Reference Card

| API | Method | Request Body | Response Time | Response |
|-----|--------|--------------|--------------|----------|
| **queueTask** | POST | `{"id":"...","task":"...","taskParams":{},"time":N}` | After task finishes | `{"id":"...","status":"DONE"}` or `"STOPPED"` |
| **checkStatus** | POST | `{"id":"..."}` | Immediate | `{"id":"...","status":"QUEUED\|RUNNING\|DONE"}` |
| **stopTask** | POST | `{"id":"..."}` | Immediate | `{"id":"...","status":"STOPPED"}` |

---

## Key Points to Highlight During Demo

1. **FIFO Ordering:** Tasks are executed in the order they were queued.
2. **Concurrent Execution:** Up to N tasks run simultaneously (N = worker thread count).
3. **Non-blocking Status Check:** `/checkStatus` returns immediately without waiting.
4. **Task Cancellation:** Can stop tasks while QUEUED or RUNNING.
5. **Duplicate Prevention:** Same task ID cannot be queued twice (409 error).
6. **Response Timing:** `/queueTask` waits until task completes or is stopped.

---

## Testing Robustness

Use the provided `robustness-test.ps1` script to demonstrate:
- Concurrent task execution
- Duplicate ID rejection
- Status checking during execution
- Stopping queued tasks
- Stopping running tasks
- Unknown ID handling

Run: `.\robustness-test.ps1` (make sure app is running first)
