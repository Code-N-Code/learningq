# LearningQ courses and learning roadmap

Version 1.0 | 4 December 2026 | Planning companion to the original user-management roadmap

Build the curated course experience: an Android learner chooses several courses, follows small ordered chunks, works through an interleaved queue and sees progress. This roadmap adds the work deliberately excluded from the original authentication plan.

## Two roadmaps, separate numbering

- Original: backend milestones 01-28 plus Android authentication A1-A4. The original PDF is preserved unchanged in this folder.

- New: course/backend milestones C1-C11, followed by mobile learning milestones M1-M4 and release gates R1-R6. These labels never replace the original numbers.

- C8 is enrolment, C9 is progress tracking and C10 is the learning queue. They are core V1 work, not optional extras.

## V1 boundaries

We author courses and their chunks ourselves. A chunk is one manageable learning task with clear instructions and completion criteria, supported by videos, notes or practice links. Courses follow a linear chunk order; the queue interleaves courses without violating that order.

Android remains the primary learning client. The existing website supplies email verification. A browser-based learning application, public authoring/admin interface, automated video splitting, user-created courses, graded submissions, payments, recommendations and notifications are outside the initial V1 scope.

## Implementation and review

C1-C11 are planned, not implemented. Each milestone is a bounded reviewable change with an acceptance gate. The user runs tests, reviews changes and performs commits/deployments; the assistant must not commit or deploy for this project. Creating this roadmap authorizes documentation only.

| Track | Purpose |
| --- | --- |
| 01-28 / A1-A4 | Identity, account lifecycle and Android authentication |
| C1-C7 | Curated content foundation and public read APIs |
| C8-C11 | Enrolment, progress, queue and complete API flow |
| M1-M4 / R1-R6 | Android learning experience and release readiness |


# Baseline and implementation order

## Checked repository baseline

On 4 December 2026, the backend repository contains user-management implementation through milestone 13. Latest observed commit: 1dd32a0 (persist HTTP sessions with Spring Session JDBC). Controllers cover signup, CSRF, verification and resend; migrations V1-V3 create users, auth tokens and Spring Session tables. No course/chunk/enrolment/progress/queue implementation was found. Test and deployment outcomes must be recorded separately from code presence.

Current stack: Java 25, Spring Boot 4.1.2, Maven wrapper, MariaDB 11.8, JPA, Flyway, Spring Security and JDBC sessions. Use existing BINARY(16) application UUIDs and UTC DATETIME(6) conventions. The original PDF proposed MySQL; preserve that historical document but use the current MariaDB project decisions for new work.

The user reports deployment on Cloud Run with API origin https://api.icodencode.com. Website origin: https://icodencode.com. Verification mail uses support@icodencode.com via Hostinger. This documentation task does not establish the exact deployed revision or verify live service behavior.

## Dependencies

- C1-C7 can proceed before login: they expose only reviewed published content, with no learner-specific data.

- Finish original 14 (session-based login) and 15 (current-user profile) before exposing C8-C10. Identify the learner from the authenticated principal, never from a client-selected user_id.

- Original 16-22 add logout/recovery/profile/deletion. Extend account deletion and revocation checks to learning data before release.

- Original 23-28 and A1-A4 remain required for their authentication/security/CI/mobile scope. Course work does not silently mark those complete.

- M1-M4 depend on both the relevant course endpoints and Android authentication A1-A4. M labels cover new learning screens, not a second authentication implementation.

## Suggested sequence

C1 -> C2 -> C3 -> C4 -> C5 -> C6 -> C7; complete original 14-15 before C8 -> C9 -> C10 -> C11. Then finish M1-M4 and all applicable R gates while completing the original account-management roadmap.

## Ownership and authoring

Use a controlled reviewed import for initial content. Do not add anonymously accessible course-write endpoints. Human-authored Number Theory content and actual resource URLs are needed for C7; placeholders are not a published curriculum.


# Course content schema

Proposed V1 schema. Final lengths and constraints are reviewed in C1-C3; this is not an applied migration.

## courses

| Column | Purpose |
| --- | --- |
| id | BINARY(16) UUID primary key |
| slug | VARCHAR(160), required unique public identifier |
| title / description | Required title; TEXT description of scope and outcomes |
| difficulty / status | Difficulty enum; DRAFT, PUBLISHED or ARCHIVED |
| created_at / updated_at | UTC DATETIME(6) |

## course_chunks

| Column | Purpose |
| --- | --- |
| id / course_id | Stable chunk UUID; foreign key to courses |
| sequence_number | Positive integer; unique within the course |
| title | Required task title |
| instructions_markdown | LONGTEXT: notes, instructions and completion criteria |
| estimated_minutes | Positive bounded estimate, not measured learning time |
| status / timestamps | Draft/published/archived status; UTC timestamps |

## chunk_resources

| Column | Purpose |
| --- | --- |
| id / chunk_id | Resource UUID; foreign key to course_chunks |
| resource_type / title | VIDEO, ARTICLE or PRACTICE; required display title |
| url | Bounded validated HTTPS URL; no arbitrary server-side fetching |
| sequence_number | Positive integer; unique within the chunk |
| start_seconds / end_seconds | Optional video segment bounds; nonnegative, end after start |
| created_at / updated_at | UTC timestamps; optional credit/license metadata reviewed at C3 |

Indexes: unique course slug, (course_id, sequence_number), (chunk_id, sequence_number), and foreign-key lookup indexes. Add SQL checks for enum values and numeric bounds. Keep application and database validation consistent. Public responses use DTOs, never JPA entities.

No section/prerequisite graph is required for V1. If sections become necessary, add them as a focused migration without making chunk identity depend on a display position.


# Enrolment and progress schema

Learner data belongs to the authenticated account and must remain separate from the content definition.

## user_courses

| Column | Purpose |
| --- | --- |
| user_id / course_id | Foreign keys; composite primary key or equivalent unique constraint |
| status | ACTIVE, PAUSED or COMPLETED |
| enrolled_at / updated_at | UTC timestamps; re-enrolment does not create duplicate rows |
| completed_at | Nullable; set only when the agreed completion rule is satisfied |

## user_chunk_progress

| Column | Purpose |
| --- | --- |
| user_id / chunk_id | Foreign keys; unique pair; stable chunk identity |
| status | IN_PROGRESS or COMPLETED; no row means not started |
| started_at / completed_at | UTC timestamps; retain original completion on duplicate requests |
| updated_at | UTC timestamp of the latest actual state transition |

Write progress only for an eligible chunk in an enrolled course; enforce that relationship transactionally in the service. Do not trust an arbitrary chunk UUID to imply enrolment. Add user-first and course/chunk lookup indexes for actual queries. Account deletion must remove all of the user's enrolments, progress and later queue state.

## Proposed V1 learning contract to confirm

- Completion is explicitly self-reported. Opening a chunk, watching a video or following a problem link does not automatically prove completion.

- Follow a course in order. Repeating a completion request is idempotent and does not advance the queue or count progress twice.

- Pausing retains progress and excludes a course from new queue selection; resuming continues from the first unfinished eligible chunk.

- Published course structure is frozen for the initial release; substantial restructuring uses a new course edition/identity. Small typo or link corrections do not erase progress.

- Archiving stops new enrolments and queue selection while retaining learner history. Define historical content access explicitly; never silently delete progress.

These are working defaults for planning, not requirements already approved by the user. Confirm them before C4/C8/C9. Course completion percentage uses a clearly defined published-chunk denominator; do not let unrelated content edits silently change earned progress.


# C1 to C3 content foundation

## C1 | Course model

Depends on: Existing persistence/Flyway conventions.

Build: Add courses migration, entity, repository, slug/status validation and timestamps. Keep all content writes internal.

Acceptance: Fresh MariaDB migration and schema validation pass; duplicate slugs and invalid status fail; UTC/UUID round trips work.

Boundary: One content table and persistence layer. No learner enrolment or public write API.

## C2 | Ordered chunks

Depends on: C1.

Build: Add course_chunks, stable IDs, instructions, estimated duration, course FK and unique positive order. Define a service for retrieving ordered chunk definitions.

Acceptance: Ordering is deterministic; duplicate positions, invalid duration and missing course fail; empty courses and draft chunks are handled explicitly.

Boundary: One chunk table. No queue algorithm or cross-course prerequisites.

## C3 | Chunk resources

Depends on: C2.

Build: Add resource types, URLs, display order and optional video bounds. Validate URLs, lengths and timestamp combinations; retain resource credit where needed.

Acceptance: Resources round-trip in order; invalid protocols, duplicates and invalid video ranges fail; no backend request is made to fetch an arbitrary resource URL.

Boundary: One resource table. No video hosting, scraping, auto-grading or automatic chunk generation.

## Example authoring structure

Course: Number Theory -> Chunk 1: Understand GCD -> explanation video and notes -> Chunk 2: Implement Euclid's algorithm -> instructions and selected practice links. Each chunk states an achievable outcome; a long video may be split by timestamps rather than copied or re-hosted.


# C4 and C5 publishing and catalogue

## C4 | Publishing rules

Depends on: C1-C3 and the content-lifecycle decisions.

Build: Add a controlled publishing service/import validation: required metadata, valid ordering, usable chunks/resources and draft visibility. Agree on structural immutability and archive behavior.

Acceptance: A public caller cannot retrieve a draft course, draft chunk or its resources by guessing IDs; invalid content cannot be published; legitimate nonsemantic corrections preserve IDs/progress.

Boundary: No public admin/editor interface. Publishing is an internal operation, not permission granted by CORS.

## C5 | Course catalogue API

Depends on: C4.

Build: Add bounded pagination and stable sorting for GET /api/v1/courses; add GET /api/v1/courses/{slug} for published metadata and a safe course outline.

Acceptance: Only published courses appear; page size is capped; unknown/draft identifiers have safe responses; queries do not load every resource or expose internal entities.

Boundary: Public read-only DTO endpoints. No enrolment flags for anonymous callers and no personal data in cacheable responses.

## API conventions

Keep /api/v1, snake_case JSON, explicit DTOs, safe ProblemDetail errors and the project's security-default-deny approach. Whitelist only required GET routes. Extend configured CORS routes/methods for an actual website client; do not add wildcard credentialed access. Decide public cache lifetime and validators separately from authenticated no-store responses.

Catalogue fields should support selection: course title, description, difficulty, available chunk count and approximate total effort. Estimates are editorial guidance, not promises of mastery or tracked study time.


# C6 and C7 deliver real learning content

## C6 | Chunk content API

Depends on: C4-C5.

Build: Add GET /api/v1/courses/{slug}/chunks/{chunk_id} for published instructions and ordered resources. Check parent-course and child-chunk visibility together.

Acceptance: A chunk cannot be read through a different course slug; draft resources/content do not leak; missing/archived cases follow the publishing policy.

Boundary: Public published content reads only. UI may show ordering, but authenticated progress rules must be enforced by C9.

## C7 | Author Number Theory

Depends on: C1-C6 plus reviewed content and real links from the author.

Build: Write the course outcomes and chunk list; prepare a versioned import manifest with stable source IDs/slugs. Validate the entire manifest before writing and import idempotently.

Acceptance: Re-import creates no duplicates; a failed import is not partially published; video bounds and practice links are reviewed; published content can be browsed through the APIs.

Boundary: Author-curated content and a controlled import. Do not invent links or mix ongoing content editing into already-applied Flyway migrations.

## Illustrative outline, not the final curriculum

| Order | Learning task | Example effort |
| --- | --- | --- |
| 1 | Understand GCD and work examples | 15 min |
| 2 | Implement Euclid's algorithm and practise | 25 min |
| 3 | Understand trial-division primality testing | 20 min |
| 4 | Implement the sieve of Eratosthenes | 30 min |
| 5 | Apply modular arithmetic rules | 20 min |
| 6 | Implement binary exponentiation | 25 min |

Refine prerequisites and exercise difficulty before publication. These estimates and titles are examples, not completed editorial work. Keep rights/attribution and links to the original source with imported content.


# C8 and C9 enrolment and progress

## C8 | Course selection and enrolment

Depends on: C7; original 14-15 implemented and verified.

Build: Add user_courses and authenticated enrol/list/pause/resume services and APIs. Derive user identity from the session principal. Retain existing progress across pause/resume.

Acceptance: Duplicate enrolment returns a consistent existing result; unpublished/archived courses cannot be newly enrolled in; one user cannot see/change another user's enrolment.

Boundary: Enrolment lifecycle, not queue generation. Confirm whether withdrawal exists in V1; do not invent destructive reset semantics.

## C9 | Chunk progress and course summary

Depends on: C8.

Build: Add user_chunk_progress, authenticated start/complete APIs and course progress summaries. Enforce enrolment and agreed sequential prerequisites transactionally.

Acceptance: Completion retries do not duplicate records, timestamps or counts; two devices cannot complete conflicting next steps; paused/archived behavior is defined; course completion and its timestamp are consistent.

Boundary: Self-reported progress. No auto-grader, mandatory watch-time tracking, score or mastery claim.

## Illustrative endpoint shapes

- POST /api/v1/users/me/courses with a course_id; GET /api/v1/users/me/courses.

- PATCH /api/v1/users/me/courses/{course_id} for explicit allowed state transitions only.

- POST /api/v1/users/me/chunks/{chunk_id}/start and /complete; GET a personal course-progress summary.

Finalize bodies/statuses before implementation. Do not accept user_id, completion counts or arbitrary account-control fields from the client. Reuse session revocation/absolute-expiry checks from original milestone 14. State-changing browser requests retain CSRF protection.


# C10 the learning queue

## C10 | Interleave eligible course chunks

Depends on: C8-C9 and an agreed queue policy.

Build: Build an authenticated queue that selects unfinished eligible chunks from active courses while preserving each course's order. Return enough content summary for the client to continue learning.

Acceptance: Stable behavior across refresh, restart and concurrent devices; no draft/paused/completed-course leakage; no progress skipping or duplicate advancement after request retries.

Boundary: Begin with a simple deterministic policy. No ML recommendations, spaced repetition or calendar scheduling unless requested.

## Working policy to confirm before coding

- Find the first unfinished eligible chunk in each active, available course. Do not queue a later chunk ahead of its required earlier chunk.

- Use round-robin across courses, with deterministic ordering and a persisted per-user cursor. Do not use per-instance memory to remember whose turn comes next.

- GET /api/v1/users/me/queue is read-only. Refreshing the screen must not consume a turn or complete work.

- Advance the cursor only on the chosen successful progress transition, in the same transaction as that progress update. A duplicate completion does not advance twice.

- Define the handling of an already-started chunk, course pause/resume, archival, new enrolment and all-courses-completed before selecting final tables.

## Persistence decision

A small user_queue_state record keyed by user_id can hold the last completed/served course and concurrency version. Add it in C10 if cursor state cannot be safely derived from durable progress. Five core content/learner tables remain C1-C9; a queue-state table is an explicit C10 extension, not an assumed existing table.

## Useful examples for acceptance

With active courses A, B and C, completing A1 offers B1, then C1, then A2. Pausing B excludes it without deleting B1's progress. Refreshing the queue changes nothing. If two devices complete A1, it counts once and advances at most once. An empty queue distinguishes no enrolments, all paused, unavailable content and genuinely completed learning.


# C11 verify and document the API experience

## C11 | Complete-flow verification

Depends on: C1-C10; relevant original authentication features.

Build: Connect published catalogue -> enrolment -> queue -> chunk start/completion -> pause/resume -> course completion. Add race/regression checks, query review and operational/API documentation.

Acceptance: The full flow passes on MariaDB with real security filters. Unknown/malformed/unauthorized requests and expired/revoked sessions behave safely; earlier focused checks still pass.

Boundary: Integration and documentation. Fix discovered defects in focused changes rather than treating the final gate as a substitute for earlier checks.

## Verification matrix

| Area | Required evidence |
| --- | --- |
| Schema/import | Fresh migration; constraints; repeat import; failed import rollback |
| Visibility | Draft/archived policy applied to catalogue, chunk and resource reads |
| Ownership | Two accounts cannot access or mutate each other's learning state |
| Progress | Retry, concurrent completion, pause/resume and no double counting |
| Queue | Stable ordering, durable cursor and recovery after ambiguous responses |
| Sessions | JDBC session across restart/instances; CSRF; revoked/expired login |
| Lifecycle | Account deletion removes personal learning rows; no stale usable session |
| Performance | Bounded page sizes; relevant indexes; no avoidable N+1 resource loads |

## API and delivery documentation

Document DTOs, error/status codes, published visibility, ordering, enrolment/progress transitions, retry behavior, queue policy, privacy and content-change rules. Extend the original milestone 27 API documentation and milestone 28 CI checks rather than creating competing versions.

The user runs the checks and records commands, results and commit hashes. Do not describe planned tests as passing. A successful build is not evidence of database races, mobile recovery or deployed browser behavior.


# Android learning milestones M1 to M4

These fill the course experience missing from original A1-A4. A1-A4 still own Android authentication, secure cookies and account recovery.

## M1 | Browse courses and outlines

Depends on: C5-C7; Android app scaffold.

Build: Add catalogue, course detail and chunk outline screens with bounded loading and useful empty/error states.

Acceptance: Real published data displays; drafts stay hidden; accessibility labels, readable text and small-screen layouts are checked.

Boundary: Read experience; no new login mechanism.

## M2 | Select and manage courses

Depends on: C8; original Android authentication integration.

Build: Add enrolment and active/paused course screens using the shared authenticated API client.

Acceptance: Selection survives app restart; duplicate taps do not create duplicates; account switching clears personal cached data.

Boundary: Course selection and state management.

## M3 | Learn from the queue and record progress

Depends on: C9-C10; M2.

Build: Add queue, chunk instructions/resources, explicit start/complete actions and progress summaries. Provide retry and already-completed states.

Acceptance: Completion updates queue/progress; links open safely; timeouts are not falsely reported as success or blindly replayed.

Boundary: Online-first V1. Offline write synchronization and playback-position tracking require later design.

## M4 | Verify mobile learning lifecycle

Depends on: C11; M1-M3; original A2-A4.

Build: Exercise process death, network loss, expired/revoked sessions, two devices, course archival and account deletion.

Acceptance: No mixed-account data; no duplicate completion; offline startup explains network state without falsely completing learning or discarding valid credentials.

Boundary: Mobile acceptance and notes; no invented app-store/deployment status.


# Additional release gates R1 to R6

These address cross-cutting product work not solved by an authentication-only roadmap. They are release requirements to assess, not claims of implementation.

| Gate | Required work and original-roadmap connection |
| --- | --- |
| R1 Content lifecycle | Reviewed authoring/import workflow, attribution, stable IDs, publication/archive policy and safe content corrections. No accidental destructive re-import. |
| R2 Account lifecycle | Extend original 17-22 revocation/recovery/deletion behavior to learner endpoints and rows. Define enrolment withdrawal, retained progress and deletion explicitly. |
| R3 Security and privacy | Complete original 23-25: authentication rate limits, compromised-password checking, HTTPS/cookies/CORS and token redaction. Add learner ownership, API/body bounds, resource-link validation and safe Markdown rendering. |
| R4 Operations and data | Build/deploy from reviewed source; database TLS/networking and secret rotation; backup/restore checks; session/token cleanup and retention; structured redacted logs and actionable failure monitoring. |
| R5 Learner usability | Course selection, a clear next action, progress/effort summaries and empty/error/offline states. Accessibility, resource availability and honest self-reported completion messaging. |
| R6 Release evidence | Finish original 26-28/A1-A4 as applicable, C11 and M4. Record deployed revisions, migrations, test results and rollback/forward-fix procedure; smoke-check API, mail and website/mobile integration. |

## Do not confuse these protections

CORS permits selected browser origins; it does not authenticate Android clients or prevent direct API abuse. CSRF protects cookie-based writes; it does not prove a learning task was completed. Email verification is not login or MFA. SQL uniqueness/idempotency and authorization are still needed for enrolment/progress operations.

## Dashboards and measurement

A basic learner overview can compose active courses, next chunk, completed/total counts and editorial effort estimates from C8-C10/M2-M3; do not create a second progress authority. Streaks, grades, time-on-task and analytics are separate future features requiring product and privacy decisions.


# Decisions, status and future handoff

## Confirm before the dependent milestone

- C2/C7: chunk size, learning outcomes, practice requirements, resource URLs and Number Theory scope.

- C4: frozen published structure versus explicit versioning; archived-content access for enrolled learners; content rights/attribution.

- C8/C9: enrolment withdrawal, sequential completion, pause/resume and whether a learner can undo/reset progress. Defaults above require confirmation.

- C10: round-robin, in-progress priority, cursor update point, queue size and behavior when courses are added/removed.

- M1-M4: Android repository, navigation, UI conventions and online-first scope; original A milestones decide secure session storage.

- R gates: rate limits, compromised-password checker, retention, backups/restore, monitoring thresholds and production session lifetimes.

## Status ledger at creation

| Track | Status |
| --- | --- |
| Original 01-13 | Implemented in repository; latest observed commit 1dd32a0. Record verification/deployment evidence separately. |
| Original 14-28 / A1-A4 | Pending in this roadmap snapshot; recheck source before implementation. |
| C1-C11 | Planned; no course feature code or migrations created by this task. |
| M1-M4 / R1-R6 | Planned; gate evidence must be recorded individually. |

## Record after each milestone

Milestone ID and scope; implementation status; user-created commit hash; migration versions; test/check commands and result; deployed revision if any; decisions changed; known limitations; next dependent milestone. Keep implementation, verification and deployment as separate fields.

## Future chat context

Read docs/roadmaps/README.md, the original user-management PDF and this roadmap. Check current repository instructions, Git status, source and migrations. Preserve the 01-28/A1-A4 and C1-C11 numbering. Ask only for decisions that block the next requested step. Do not commit or deploy; the user owns testing and commits. Do not treat this plan as permission to implement all milestones.

## Document sources and maintenance

Source: the original planning PDF dated 28 October 2026, the accepted C1-C11 discussion, subsequent user preferences and the current backend source/README. The copied original is an archive, not a current configuration reference. Current decisions include MariaDB, the 8-128-character password rule with uppercase/special characters, Cloud Run and the icodencode.com domains.

The Markdown and PDF editions of this course roadmap contain the same planned content. Update the editable Markdown and regenerate/review the PDF together; do not maintain conflicting status claims. No cloud settings or application behavior were changed to produce these documents.
