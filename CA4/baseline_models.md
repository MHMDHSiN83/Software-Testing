# Baseline Models: Equivalence Partitioning, Boundary Value Analysis & Finite State Machine

This document contains the initial AI-generated black-box models for the Course Enrollment system (`Participant`, `ScholarshipParticipant`, and `CourseEnrollment`).

---

## 1. Equivalence Partitioning (EP) & Boundary Value Analysis (BVA)

### 1.1 `CourseEnrollment` Constructor (`capacity`, `basePrice`, `advancedCourse`)

| Parameter | Valid Equivalence Partitions | Invalid Equivalence Partitions | BVA Values | Expected Behavior |
|---|---|---|---|---|
| `capacity` | `[1, Integer.MAX_VALUE]` | `(-∞, 0]` | `0` (invalid), `1` (valid), `2` (valid) | `< 1` throws `IllegalArgumentException`; `>= 1` succeeds |
| `basePrice` | `[0, Long.MAX_VALUE]` | `(-∞, -1]` | `-1` (invalid), `0` (valid), `1` (valid) | `< 0` throws `IllegalArgumentException`; `>= 0` succeeds |
| `advancedCourse` | `{true}`, `{false}` | — | `false`, `true` | Controls prerequisite enforcement during registration |

### 1.2 `register(Participant, nowEpochMinute)` — Input Validation & Capacity

| Parameter / Attribute | Valid Equivalence Partitions | Invalid Equivalence Partitions | BVA Values | Expected Outcome |
|---|---|---|---|---|
| `participant` | Non-null `Participant` / `ScholarshipParticipant` | `null` | `null` | Throws `NullPointerException` |
| `participant.id` (after trim) | Non-blank unique ID | `null` (in `Participant` ctor), blank (`""`, `"   "`), duplicate ID | `""`, `"   "`, `"A"`, duplicate `"A"` | `null` -> `NPE`; blank -> `REJECTED` (`EMPTY_ID`); duplicate -> `ALREADY_PROCESSED` |
| `age` | `[16, 100]` | `(-∞, 15]`, `[101, +∞)` | `15` (invalid), `16` (valid), `100` (valid), `101` (invalid) | Out of `[16, 100]` -> `REJECTED` (`AGE_OUT_OF_RANGE`) |
| `blacklisted` | `{false}` | `{true}` | `false`, `true` | `true` -> `REJECTED` (`BLACKLISTED`) |
| `completedCourses` | `[0, Integer.MAX_VALUE]` | `(-∞, -1]` | `-1` (invalid), `0` (valid), `1` (valid) | `< 0` -> `REJECTED` (`INVALID_HISTORY`) |
| Prerequisite (`advancedCourse`, `placementTestPassed`, `prerequisiteWaiver`) | `advanced == false`, OR `placementTestPassed == true`, OR (`ScholarshipParticipant` & `prerequisiteWaiver == true`) | `advanced == true` AND `placementTestPassed == false` AND no waiver | All combinations of `(advanced, passed, waiver)` | Unsatisfied -> `REJECTED` (`PREREQUISITE`) |
| `scholarshipPercent` (`ScholarshipParticipant` only) | `[0, 100]` | `(-∞, -1]`, `[101, +∞)` | `-1` (invalid), `0` (valid), `100` (valid), `101` (invalid) | Out of `[0, 100]` -> `REJECTED` (`INVALID_SCHOLARSHIP`) |
| `activeEnrollmentCount` vs `capacity` | `active < capacity` (seat available); `active >= capacity` (full) | — | `capacity - 1`, `capacity`, `capacity + 1` | `< capacity` -> `PAYMENT_REQUIRED` (`PENDING_PAYMENT`); `>= capacity` -> `WAITLISTED` |

### 1.3 `calculatePayableAmount(Participant)` — Discount & Pricing Logic

| Input / Condition | Equivalence Partitions | BVA Values | Expected Discount / Effect |
|---|---|---|---|
| `completedCourses` | `<= 0` (base 5%), `> 0` (base 15% & loyalty eligible) | `0`, `1` | `0` -> 5% base; `1` -> 15% base |
| `age` (for loyalty) | `<= 30` (satisfies age clause), `> 30` (fails age clause unless `ScholarshipParticipant`) | `30`, `31` | `30` -> loyalty eligible (if other clauses hold); `31` -> not eligible for regular participant |
| `placementTestPassed` | `true`, `false` | `false`, `true` | Must be `true` for +10% loyalty discount |
| Participant type | `Participant`, `ScholarshipParticipant` | — | `ScholarshipParticipant` bypasses `age <= 30` for loyalty and takes `max(discount, scholarshipPercent)` |
| Total discount cap | `[0, 100]`, `> 100` (e.g., 95% scholarship + 10% loyalty) | `90 + 10 = 100`, `95 + 10 -> 100` | Capped at `100%` (`payableAmount == 0`) |

### 1.4 `pay(participantId, paymentAccepted, nowEpochMinute)` — Attempts & Lockout Timing

| Input / State | Equivalence Partitions | BVA Values | Expected Outcome |
|---|---|---|---|
| `failedAttempts` (on failure) | `{0, 1}` -> increments to `1, 2` (`FAILED`); `>= 2` -> increments to `>= 3` (`LOCKED`) | `1`, `2`, `3` | 1st & 2nd failure -> `FAILED`; 3rd failure -> `LOCKED` for 15 minutes |
| `nowEpochMinute` vs `lockedUntilEpochMinute` (when `LOCKED`) | `now < lockedUntil` (still locked); `now >= lockedUntil` (unlocks to `PENDING_PAYMENT`) | `lockedUntil - 1`, `lockedUntil`, `lockedUntil + 1` | `< lockedUntil` -> `LOCKED`; `>= lockedUntil` -> unlocks and processes payment |

---

## 2. Finite State Machine (FSM) Model

### 2.1 States (per Participant Record)

Note: `Status.NEW` is defined in the enum, representing the conceptual pre-registration state (prior to any record existing in `records`, where `getStatus(id)` returns `null`).

| State | Description | Active Seat? |
|---|---|---|
| `NEW` (unregistered / `null`) | Participant has not yet called `register()`. | No |
| `REJECTED` | Registration failed validation. Terminal state. | No |
| `PENDING_PAYMENT` | Seat reserved; awaiting successful payment. | Yes |
| `WAITLISTED` | Course was at capacity; participant is queued in FIFO `waitlist`. | No |
| `LOCKED` | 3+ failed payment attempts; blocked until `nowEpochMinute >= lockedUntilEpochMinute`. | Yes |
| `ENROLLED` | Payment succeeded; participant is enrolled in the course. | Yes |
| `CANCELLED` | Registration/enrollment was cancelled (or refunded). Terminal state. | No |

### 2.2 State Transition Table

| Current State | Event / Operation | Guard Condition | Next State | Return Value / Side Effects |
|---|---|---|---|---|
| `NEW` | `register(p, t)` | Validation fails | `REJECTED` | `REJECTED`; `payableAmount = 0`; audit `REJECTED:...` |
| `NEW` | `register(p, t)` | Valid & `activeCount < capacity` | `PENDING_PAYMENT` | `PAYMENT_REQUIRED`; audit `PAYMENT_REQUIRED:...` |
| `NEW` | `register(p, t)` | Valid & `activeCount >= capacity` | `WAITLISTED` | `WAITLISTED`; appended to `waitlist`; audit `WAITLISTED:...` |
| Any registered state | `register(p, t)` | `records.containsKey(id)` | *(unchanged)* | `ALREADY_PROCESSED` |
| `PENDING_PAYMENT` | `pay(id, true, t)` | — | `ENROLLED` | `PAID`; `failedAttempts = 0`; audit `PAYMENT_ACCEPTED:...` |
| `PENDING_PAYMENT` | `pay(id, false, t)` | `failedAttempts + 1 < 3` | `PENDING_PAYMENT` | `FAILED`; `failedAttempts++`; audit `PAYMENT_FAILED:...` |
| `PENDING_PAYMENT` | `pay(id, false, t)` | `failedAttempts + 1 >= 3` | `LOCKED` | `LOCKED`; `lockedUntil = t + 15`; audit `LOCKED:...` |
| `PENDING_PAYMENT` | `cancel(id)` | — | `CANCELLED` | `CANCELLED`; audit `CANCELLED:...` (no waitlist promotion) |
| `LOCKED` | `pay(id, any, t)` | `t < lockedUntil` | `LOCKED` | `LOCKED` |
| `LOCKED` | `pay(id, true, t)` | `t >= lockedUntil` | `ENROLLED` | `PAID`; unlocks, `failedAttempts = 0`; audit `UNLOCKED`, `PAYMENT_ACCEPTED` |
| `LOCKED` | `pay(id, false, t)` | `t >= lockedUntil` | `LOCKED` | `LOCKED`; unlocks, `failedAttempts++` (`>= 3`), re-locks `t + 15` |
| `LOCKED` | `cancel(id)` | — | `LOCKED` | `NOT_CANCELLABLE` |
| `ENROLLED` | `cancel(id)` | — | `CANCELLED` | `REFUNDED`; audit `REFUNDED:...`; triggers `promoteNextWaitlisted()` |
| `ENROLLED` | `pay(id, any, t)` | — | `ENROLLED` | `NOT_PAYABLE` |
| `WAITLISTED` | `promoteNextWaitlisted()` *(internal, triggered by another participant's refund)* | Participant is first valid `WAITLISTED` entry in FIFO queue | `PENDING_PAYMENT` | Removed from `waitlist`; audit `PROMOTED:...` |
| `WAITLISTED` | `cancel(id)` | — | `CANCELLED` | `CANCELLED`; removed from `waitlist`; audit `CANCELLED:...` |
| `WAITLISTED` | `pay(id, any, t)` | — | `WAITLISTED` | `NOT_PAYABLE` |
| `REJECTED` / `CANCELLED` / `NEW` | `pay(id, any, t)` | — | *(unchanged)* | `NOT_PAYABLE` |
| `REJECTED` / `CANCELLED` / `NEW` | `cancel(id)` | — | *(unchanged)* | `NOT_CANCELLABLE` |

### 2.3 State Diagram

```mermaid
stateDiagram-v2
    [*] --> NEW
    NEW --> REJECTED : register [invalid]
    NEW --> PENDING_PAYMENT : register [valid & active < capacity]
    NEW --> WAITLISTED : register [valid & active >= capacity]

    WAITLISTED --> PENDING_PAYMENT : promoteNextWaitlisted [on another's refund]
    WAITLISTED --> CANCELLED : cancel

    PENDING_PAYMENT --> PENDING_PAYMENT : pay(false) [failedAttempts < 3]
    PENDING_PAYMENT --> LOCKED : pay(false) [failedAttempts >= 3]
    PENDING_PAYMENT --> ENROLLED : pay(true)
    PENDING_PAYMENT --> CANCELLED : cancel

    LOCKED --> LOCKED : pay [now < lockedUntil]
    LOCKED --> LOCKED : pay(false) [now >= lockedUntil, re-locked]
    LOCKED --> ENROLLED : pay(true) [now >= lockedUntil]

    ENROLLED --> CANCELLED : cancel [REFUNDED -> promotes waitlist]

    REJECTED --> [*]
    CANCELLED --> [*]
```
