# Project Memory — Professor-First Online Quiz-Taking Web Application (Java)

> **Syllabus Source:** [`Syllabus FY MCA NEP Scheme 2024-25 Final 19.07.2024.pdf`](./Syllabus%20FY%20MCA%20NEP%20Scheme%202024-25%20Final%2019.07.2024.pdf) (`MCABR1`, `MCA12`, `MCAL11`, `MCAL12`, `MCAP11`)
> **Reference Document:** `C:\Users\Harshal\Downloads\Quiz_project\Documentation_miniProject.docx` (`MyQAGenerator.ai`)
> **Workspace:** `c:\Users\Harshal\Downloads\JAVA_PROJECT`
> **Last Updated:** 2026-12-29

---

## 1. Project Identity & Core Mission
- **Project:** Professor-First Online Quiz-Taking & Assessment Web Application (Java / Spring Boot + JSP).
- **Core Mission:** Empower professors to rapidly author, AI-draft, organize, publish, proctor/time, auto-grade, and analyze online quizzes — while giving students a fast, distraction-free, reliable quiz-taking experience via a shareable link or quiz code.
- **Core Product Loop:** `Author / AI-Draft → Review & Publish → Conduct (Timed Attempt) → Auto-Grade & Analyze → Export`.
- **Target Experience:** Built specifically around **professor workflows** (question banks, CO/Bloom tagging, marks & negative marking, instant class analytics, print/export) rather than generic trivia.

---

## 2. Useful Concepts Adopted from Reference (`Documentation_miniProject.docx`)
From `MyQAGenerator.ai`, we adopt the proven educational workflows while upgrading the stack from Python/Flask/Firebase to **Java / Spring Boot / Spring JDBC (H2 & MySQL) / JSP**:
1. **Topic & Source-Text AI Drafting (Gemini API):** Professors can enter a topic, paste lecture notes, or upload syllabus/text files to draft questions automatically.
2. **Multi-Format Question Support:** MCQs (single/multi-correct), True/False, Fill-in-the-Blanks, and Short Answer questions.
3. **Configurable Quantity & Parameters:** Specify exact question count, difficulty, marks per question, and negative marking.
4. **Generation & Quiz History:** Save, browse, clone, and reuse past generated drafts, question banks, and quizzes.
5. **Export & Print Workflows:** Clean print/PDF/CSV output (with print CSS hiding navigation/UI chrome) for question papers, answer keys, and student grade sheets.
6. **Strict Error & Key Hygiene:** Server-side API keys only; graceful validation and clear user feedback for empty inputs, AI timeouts, invalid responses, and rate limits.

---

## 3. Non-Negotiable Architectural & Domain Principles
1. **`UI ≠ Grading / Assessment Logic`:** All scoring, timer enforcement, attempt limits, and analytics live in a pure, testable Java domain/service layer — independent of JSP, REST controllers, and DB drivers.
2. **`AI ≠ Academic Authority`:** Gemini API may draft questions (`DRAFT` status) from topics or notes, but **never** publishes directly to students or grades final marks without deterministic Java rules / professor approval.
3. **Exact Integer Scoring (`long` / `int` Hundredths):** Never use `float` or `double` for marks or percentages. Store marks in hundredths (`1.00 mark = 100`, `0.25 negative = -25`, `0.50 = 50`) so partial credit and negative marking are 100% deterministic.
4. **Never Trust Client State:** The backend ignores any client-supplied scores, answer keys, or remaining timer values. `startedAt`, `expiresAt`, and `submittedAt` are enforced server-side.
5. **Answer Key Isolation:** Correct answers and explanations are **never** serialized into student-facing DTOs during an active attempt; they are only exposed post-submission if the professor's `resultReleasePolicy` permits it.
6. **Deterministic & Auditable:** Identical attempt answers and rubric rules always produce identical scores. Every quiz lifecycle action and submission emits an `ActivityEvent` audit record.

---

## 4. V1 MVP Scope

### In Scope (V1)
- **Professor Auth & Workspace:** Register/login (Spring Session + BCrypt password hashing); manage courses/subjects and reusable question banks.
- **Quiz & Question Authoring:**
  - Create, edit, clone, archive, and publish quizzes (title, subject, duration in minutes, start/end window, shuffle questions/options, negative marking toggle, result release policy).
  - Manual question creation + **AI Draft Assistant** (topic / pasted notes / `.txt` or `.pdf` text) generating `DRAFT` MCQs, True/False, Fill-in-the-Blanks, or Short Answers for professor review.
- **Student Quiz-Taking Flow:**
  - Join via unpredictable revocable quiz link (`/quiz/{token}`) or 6-character session code + Roll No & Name (no heavy signup friction for students in V1).
  - Server-synced countdown timer, question palette (Answered / Marked for Review / Unvisited), auto-save answers, and auto-submit on expiry.
- **Auto-Grading & Professor Analytics:**
  - Instant deterministic grading for MCQ, True/False, and normalized Fill-in-the-Blanks; manual review queue for Short Answer questions.
  - Class dashboard: score distribution, average/highest/lowest, item-level difficulty (% correct per question), and Top-K leaderboard.
- **Export & Print:** Printable question paper + answer key (CSS `@media print`), and CSV gradebook export.

### Explicitly Out of Scope for V1
- Webcam/audio AI proctoring, live browser lockdown extensions, LMS LTI integration, payment/billing, peer-to-peer chat.

---

## 5. Core Data Model

| Entity | Key Fields | Purpose |
| :--- | :--- | :--- |
| `Professor` | `id`, `name`, `email`, `passwordHash`, `department`, `createdAt` | Authenticated quiz creator/grader |
| `Quiz` | `id`, `professorId`, `title`, `subject`, `accessToken`, `sessionCode`, `durationMinutes`, `totalMarksHundredths`, `negativeMarksHundredths`, `shuffleQuestions`, `status` (`DRAFT`/`PUBLISHED`/`CLOSED`), `releasePolicy`, `startsAt`, `endsAt` | Assessment container & rules |
| `Question` | `id`, `quizId`, `type` (`MCQ`/`TRUE_FALSE`/`FILL_BLANK`/`SHORT_ANSWER`), `prompt`, `optionsJson`, `correctAnswerKey`, `explanation`, `marksHundredths`, `difficulty`, `topicTag`, `bloomLevel`, `source` (`MANUAL`/`AI_DRAFT`), `approved` | Individual assessment item |
| `QuizAttempt` | `id`, `quizId`, `studentRollNo`, `studentName`, `status` (`IN_PROGRESS`/`SUBMITTED`/`AUTO_SUBMITTED`/`GRADED`), `startedAt`, `expiresAt`, `submittedAt`, `scoreHundredths` | Single student's timed session |
| `AttemptAnswer` | `id`, `attemptId`, `questionId`, `selectedAnswer`, `isCorrect`, `awardedMarksHundredths`, `needsManualReview` | Per-question student response |
| `AiGenerationLog` | `id`, `professorId`, `topicOrSourceSummary`, `questionType`, `requestedCount`, `generatedCount`, `status`, `createdAt` | History of AI-assisted drafts |
| `AuditEvent` | `id`, `quizId`, `actorType`, `actorId`, `eventType`, `metadata`, `createdAt` | Immutable audit trail |

---

## 6. Financial / Scoring Rules & Critical Invariants

### Validation & Scoring Rules
- Quiz `durationMinutes > 0`, `marksHundredths > 0`, and `negativeMarksHundredths >= 0`.
- `MCQ` / `TRUE_FALSE` questions must have non-empty options and a valid `correctAnswerKey` before a quiz can transition from `DRAFT` to `PUBLISHED`.
- A `PUBLISHED` quiz must have at least 1 approved question, and `Quiz.totalMarksHundredths == sum(approved question marksHundredths)`.
- **Attempt Guard:** Unique constraint on `(quizId, studentRollNo)` (when single-attempt) prevents duplicate submissions even under concurrent requests.
- **Timer Guard:** Submissions arriving after `expiresAt + graceSeconds` (e.g., 5s network grace) are rejected or capped to last auto-saved answers and marked `AUTO_SUBMITTED`.

### Critical Invariants (Encode as Automated Tests)
1. For every published quiz: `totalMarksHundredths == sum(question.marksHundredths)`.
2. For every graded attempt: `scoreHundredths == sum(attemptAnswer.awardedMarksHundredths)`.
3. No `AttemptAnswer.awardedMarksHundredths` exceeds `question.marksHundredths` or falls below `-quiz.negativeMarksHundredths`.
4. Student-facing quiz payload during `IN_PROGRESS` **never** contains `correctAnswerKey` or `explanation`.
5. Expired attempts cannot accept new answer mutations.
6. All scoring uses exact integer hundredths (`long`/`int`), zero floating-point drift.

---

## 7. API Blueprint & Request Pipeline

### Endpoints
- **Professor Auth:** `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/logout`
- **Quiz Management:** `POST /api/quizzes`, `GET /api/quizzes`, `GET /api/quizzes/{id}`, `PATCH /api/quizzes/{id}`, `POST /api/quizzes/{id}/publish`, `POST /api/quizzes/{id}/close`, `DELETE /api/quizzes/{id}`
- **Questions & AI Drafts:** `POST /api/quizzes/{id}/questions`, `PATCH /api/questions/{qid}`, `DELETE /api/questions/{qid}`, `POST /api/ai/draft-questions`, `GET /api/ai/history`
- **Student Session:** `GET /join/{token}`, `POST /api/attempts/start`, `PUT /api/attempts/{attemptId}/answer`, `POST /api/attempts/{attemptId}/submit`, `GET /api/attempts/{attemptId}/result`
- **Analytics & Export:** `GET /api/quizzes/{id}/analytics`, `GET /api/quizzes/{id}/leaderboard`, `GET /api/quizzes/{id}/export/csv`, `POST /api/attempts/{attemptId}/grade-manual`

### Processing Pipeline
`HTTP Request → Session/Token Auth → Role Authorization (Professor vs Student) → Input Validation → Domain Guard (Status/Timer/Attempt) → Scoring/DS Engine → DB Transaction (JdbcTemplate) → Audit Queue/AOP → DTO Response`

---

## 8. Locked Java Tech Stack & Syllabus Mapping (FY MCA NEP 2024-25)

### Tech Stack
- **Backend:** Java 17+, Spring Boot (REST + MVC), Spring IoC/DI, Spring AOP, Spring JDBC (`JdbcTemplate`, `RowMapper`, `PreparedStatement`, `ResultSetExtractor`).
- **Frontend / Views:** JSP (directives, standard actions, implicit objects, session tracking) + Mobile-First HTML5/CSS3/JS (with `@media print` for paper/scorecard export).
- **Database:** **H2** (instant local dev & JUnit integration tests) + **MySQL** (production & viva demo).
- **AI Integration:** Server-side Gemini REST client (`java.net.http.HttpClient`) behind an `AiQuestionDraftService` interface (graceful fallback/mock when API key is absent).

### Syllabus Concept Mapping
| Course | Syllabus Concepts Used | Where Applied in Project |
| :--- | :--- | :--- |
| **`MCABR1` (Core Java)** | OOP (Interfaces, Abstract Classes, Polymorphism, Encapsulation), Custom Exceptions, Packages, `StringBuilder`, Multithreading | `Question` hierarchy (`McqQuestion`, `TrueFalseQuestion`, `FillBlankQuestion`), `GradingStrategy` interface, custom exceptions (`QuizExpiredException`, `DuplicateAttemptException`), `ScheduledExecutorService` for auto-expiry |
| **`MCAL11` (Advanced DS)** | Sorting & Binary Search, Hashing, Stack, Queue, Doubly Linked List, `MaxHeap` (`reheapUp`/`reheapDown`), Graph (Adjacency Matrix + BFS/DFS) | Leaderboard sorting & Roll-No binary search; $O(1)$ token/answer hashing; `Stack` for question-nav/undo; `Queue` for grading & audit events; DLL for Next/Prev/Bookmark exam navigation; `MaxHeap` for Top-K leaderboard; `TopicGraph` (BFS/DFS) for balanced topic/prerequisite coverage |
| **`MCA12` / `MCAL12` (Adv. Java)** | Generics, Collections (`List`, `Set`, `Map`), Wildcards, Lambdas & Streams, JSP, Spring IoC/DI, Spring AOP, Spring JDBC (`JdbcTemplate`), Spring Boot REST | `ApiResponse<T>`, `GradingResult`, lambda stream analytics; JSP professor/student views; Constructor DI; `@Aspect` AOP logging & timing; `RowMapper`/`ResultSetExtractor` persistence; REST controllers |
| **`MCAP11` (Mini Project 1A)** | SRS, Gantt/Schedule, DFD, UML, Test Cases, Viva Documentation | `docs/` architecture, UML, test matrix, and viva prep |

---

## 9. Recommended Build Order
1. **Domain & Scoring Engine (Pure Java + `MCAL11` DS):** `Question` models, `GradingStrategy`, integer hundredths scoring, `MaxHeap` leaderboard, `NavigationList` (DLL), `AuditQueue`, `TopicGraph`, and unit tests verifying all invariants.
2. **Database Schema & Spring JDBC Layer:** H2/MySQL schema, `JdbcTemplate` repositories with `RowMapper` / `ResultSetExtractor`.
3. **Spring Boot Services, AOP & REST API:** Auth, Quiz lifecycle, Attempt timer/submission guards, `@Aspect` audit logging, Gemini AI draft service.
4. **JSP & Web UI:** Professor Dashboard, Quiz Builder + AI Draft modal, Timed Student Exam Runner, Analytics & Print/CSV Export.
5. **Verification & Documentation:** Integration/unit test suite, live browser verification, and `MCAP11` project report artifacts.
