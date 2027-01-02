# myhealth: backend

REST API of a personal health app: meals, exercise and weight, to see each week if a diet needs a change
(Java 25, Spring Boot 4, Gradle with version catalog, PostgreSQL).

The standards shared by all the owner's backends are in `../../claude/backend.md`. When this file says
something different, this file wins.

## Main principles (always apply)

1. **Keep it simple.** Before proposing any solution, check it against this principle first.
   Pick the simplest option that works: no extra layers, no interfaces with a single
   implementation, no abstractions or tooling "for later". If a more complex option seems
   necessary, explain why the simple one is not enough.
2. **Work by features.** All work is organized as features listed in [FEATURES.md](FEATURES.md).
   - Work on **one feature at a time**.
   - A new idea found during a session goes into `FEATURES.md` (Phase 2, unless the goal of
     Phase 1 can't be met without it). It waits until the current feature is finished.
   - When a feature is finished, mark it `[x]` before the user commits.

## Working rules

- **Questions.** A question without an answer is never a yes. Claude repeats the ones the user didn't
  answer, and waits for an explicit answer to each one.
- **Skills.** Every feature starts with Grill Me (the `grilling` skill): it asks about everything still
  undecided before the plan. Before suggesting the commit message, Claude reminds the user to run
  `/ponytail-review`, and waits for the answer.
- **The user's lists.** Changes in `FEATURES.md` that Claude didn't make are the user's, on purpose.
  Claude mentions them in one line and continues.
- **Temporary files** (scripts, test data, notes) never go inside the repository.
- **This repository is public.** Never leave a password, a key or personal data in any file, and never
  real health data: tests and examples use invented data.
- **Exceptions to the rules.** When Claude considers it necessary, it can propose an exception to
  any rule in this file, but it always asks the user first, explains why, and waits for the
  answer. No rule can be skipped with only a warning.
- **Only this repository.** Never work in another repository or project than the one the session
  has open: no file changes, no branches, no git. Reading the others and running them locally is
  fine. The only place outside to write in is the workspace guide (next rule).
- **Important decisions are stored in the workspace guide.** When a decision matters for the
  future, add one line to `../../claude/decisions.md` (date, project, decision, why), and keep
  the detail here.
- **Approval before any file change.** Before creating or modifying any file, describe what
  will be done. For several changes, give a numbered task list. Implement only after the user
  approves it. Unrelated or additional changes found along the way need a new approval.

- **Libraries and tools go in the plan.** While planning a feature, look for libraries, packages
  or tools that can help, and propose the useful ones in the plan (what for, and why it is better
  than doing without it). Never propose or add one during the execution: if one turns out to be
  needed, stop and go back to the plan with the user.

- **One branch per feature.** Never work on `main`. Before starting a new feature, check
  whether `main` has changes to pull from `origin`; if it does, ask the user before pulling.
  Then suggest a branch name (`feature/NNN-short-name`, numbered in sequence) and ask the
  user to confirm it. Once confirmed, create the branch from `main` and do all the feature's
  work there.

- **Git responsibilities.** Never commit: commits are the user's responsibility. Pushing and
  creating pull requests are Claude's, only when the user asks:
  - Push only what the user has committed; if there are uncommitted changes, warn before pushing.
  - Never force-push and never push to `main`; only feature branches.
  - Create PRs against `main` with a summary and test plan. Never merge them.
  - When the work of the plan is complete, suggest a short commit message.

- **Frontend notes.** When a decision or hint affects the frontend (API contract, headers,
  errors, domain rules the UI must follow), add it to `FRONTEND.md` in the same change. The file
  starts with the first endpoint.

- **Deployment notes.** When a feature adds something a deployment needs (a property, a file, a
  secret, a database step, a network rule), add it to the *Deploy* section of
  [README.md](README.md) in the same change (a new setting goes in its settings table, with its
  environment variable), so no setting is forgotten when deploying.

- **Never delete database rows Claude didn't create.** Only test rows Claude added itself may be
  deleted, selected by their own ids or test user, never by a broader condition. Before deleting,
  tell the user which rows (tables, counts and whose they are).

- **Temporary fixes are hardcoded** with a `TEMPORARY:` comment that explains what replaces
  them and when. Configuration properties and environment variables are only for settings
  that will stay.

## Project decisions

### What the app does

- **Purpose:** compare the calories eaten with the calories burned, and see each week, together with the
  weight, if the diet needs a change. The app gives numbers and a comparison, **never medical advice**.
- **Users:** it is for the owner, but every row belongs to a user and is only visible to that user. There
  is no sharing.
- **Goal:** lose, maintain or gain weight, chosen in the app. Losing and gaining have an optional speed in
  **grams per week** (a whole number from 50 to 900, 250 if it isn't chosen); maintaining has none. The
  app suggests a daily calorie target and the user can change it, always inside the *Health limits*. Each
  change of goal is saved with its date, and a week uses the goal it had.
- **Target:** the same every day, also on days with exercise. It starts from the estimate (resting +
  daily movement, adjusted to the goal). After two weeks of records, the app suggests a new one from the
  real average burned, and it only changes if the user accepts it. A new weight changes the suggestion,
  never the target. If the speed needs fewer calories than the health limit, the app suggests the limit
  and says which speed to expect.
- **Goals:** the goal, its speed and its target are one record with its start date. Any change creates a new
  one that starts today, and only today's can be replaced, so they have no edit, no delete and no
  `version` in the request. The client sends the day of the user's device.
- **Suggested target:** burned (resting × activity level) plus or minus 1.1 kcal a day for each gram per week
  (7,700 kcal per kg), rounded to 10 kcal. It needs a profile and a weight, and uses the last weight.
- **Lowest target the user can choose:** the one that loses 900 g per week, and never below the lowest daily
  target of the *Health limits*. There is no similar highest one, because exercise isn't in the estimate.
  Rounding to 10 kcal can pass the 900 g by up to 5 g, which is accepted.
- **A target can end below the health limit** if the sex is corrected later. It is kept and marked
  (`belowLimit`), and the app asks for a new one.
- **Plan and record are different things.** The weekly plan says what is expected; the daily record says
  what happened. The user confirms, changes, skips or adds, and **only what is confirmed counts**.
- **Calories burned** in a day have three parts: resting (Mifflin-St Jeor, from weight, height, age and
  sex), daily movement (the activity level, which describes daily life **without exercise**) and
  exercise. All are estimates, and the weight over several weeks is what confirms them.
- **Activity levels**, as a factor of the resting calories: `MOSTLY_SITTING` 1.4, `LIGHT_MOVEMENT` 1.5,
  `ON_YOUR_FEET` 1.6 and `PHYSICAL_WORK` 2.0. Adapted from the examples of the
  [FAO](https://www.fao.org/4/y5686e/y5686e07.htm) (table 5.1), rounded and without the exercise.
- **Profile:** one per user, so it has no list and its address has no id. Height from 100 to 250 cm, age
  from 18 to 120 years (the oldest only catches typing mistakes).
- **Weight:** one per day, from 30 to 300 kg with up to 2 decimals, never in the future or before
  1900. Its list filters by dates instead of `name`, and it is really deleted.
- **Machine values** (InBody, SmartBody or another one) are optional columns of the day's weight, not a table
  of their own: a machine result is the weight of that day, so nothing is saved twice. Skinfolds and tape
  measures have their own tables, because they are taken on other days.
- **The machine's numbers are saved as printed**, also when they don't add up (SmartBody's don't). Only the
  machine and the fat are required, any machine accepts any value, and only a value out of its range or a
  part heavier than the body is rejected. The fat can come in percent: the percent is
  kept, and its kilos are calculated again if the weight is corrected.
- **Which fields each machine shows** is decided by the backend (`Machine`, `GET /machines`).
- **History of the machines:** one per value, with all the machines together, and each point says its machine.
- **Never used or saved from a machine:** its resting calories never change the target (they are only shown),
  and its scores, ideal weight and "low / normal / high" labels are left out: they sound like medical advice.
- **Skinfolds:** one session per day, with one number per fold in mm. The body fat comes from Jackson-Pollock
  with 3 or 7 folds, two separate methods, and is never saved: a correction in the profile fixes the past.
  Saving needs all the folds of at least one method for the user's sex. The kilos use the last weight up to
  that day.
- **Sources of the skinfold formulas:** [Jackson and Pollock 1978](https://doi.org/10.1079/BJN19780152) for men
  (18 to 61 years), [Jackson, Pollock and Ward 1980](https://pubmed.ncbi.nlm.nih.gov/7402053/) for women (18 to
  55), and Siri 1961 for the fat. The women's numbers were checked in two publications that quote the paper.
  Some websites have a wrong formula for men with 3 folds: never copy it from them.
- **Less reliable skinfold results:** outside the ages of the study the result is marked (`outsideStudyAge`). When
  the formula stops working (from some sum on, thicker folds give less fat, and very thin ones give 0% or
  less), the result is empty and marked (`outsideFormula`).
- **Tape measures:** one record per day in cm, with 13 optional measures (left and right apart, arms relaxed) and
  at least one filled in. The waist-hip ratio is only a number, and the tape never estimates body fat.
- **What the profile chooses** (machines, skinfold methods, tape measures) only decides which forms the app shows.
- **BMI:** calculated with the current height of the profile, only the number, without a category.
- **The watch's active calories**, one number per day typed by the user, already include daily movement
  and exercise. On a day that has them, burned = resting + active, and the other two aren't added.
- **Exercise calories** are estimated from the MET (Compendium of Physical Activities), the minutes and
  the weight. The user can correct the number. A MET already includes the energy of resting, so only
  MET − 1 is added: (MET − 1) × kilos × hours, with the last weight up to that day.
- **Exercises** are a fixed list in the code (`Exercise`), the same for every user: 23 activities, each with its levels.
  The user chooses a level, never types an exact speed, and there are no values between two levels. Each level
  has the MET and the code of the [2024 Adult Compendium](https://pacompendium.com/adult-compendium/), exactly as
  published. Outside its ages (19 to 59, on the day of the exercise) the result is marked (`outsideStudyAge`).
- **Strength exercises** aren't the activities of `Exercise`: they have sets, never calories. There is a fixed list of 50 in the
  code (`StrengthExercise`), the same for every user, and each user adds their own ones (`OwnStrengthExercise`). Each has a
  muscle group and a type, which says what a set records: kilos and repetitions, only repetitions (body weight) or seconds.
- **The own strength exercises** can be renamed and hidden, never deleted. Names can't repeat, ignoring case and accents, like
  the foods. The type can't change once some session has the exercise. An own one can have the name of a fixed one: only
  the frontend knows the translated names.
- **The list of strength exercises** comes complete, without pages or a `name` filter, because the frontend searches by the
  translated names. That is why a user can have up to 200 own ones, hidden ones too.
- **The strength session:** one per day, today or in the past. An exercise is only once in a session: its history has one entry
  per session, and a set can always be added. A session can be a copy of another one: the sets start as not done.
- **Only the done sets count,** and warm-up sets don't count in the volume or the best set, but the session and the history
  show them with their mark. The volume is kilos × repetitions, without the body weight, and the kilos of a dumbbell are
  the printed ones. The best set has most kilos, then most repetitions or seconds. Nothing of this is saved.
- **The last time** of an exercise is the last session with some done set of it, and its history has only those. The list of
  sessions has all of them.
- **In the gym the connection is bad,** so repeating a request of a session is always harmless. The sets of one exercise are
  saved together with the version of that exercise, so two exercises never conflict. Every change locks the session
  (`StrengthSessionService.find`) and raises its version, which only deleting it checks.
- **Foods** come from the USDA's FoodData Central (public domain) or are added by the user. A food chosen
  from the USDA is saved here, so the app doesn't depend on that service to show past days. Each food
  has calories, protein, carbohydrates and fat.
- **Each user has their own list of foods**, also with the USDA's: a copy, so a change of name is only theirs. Names
  can't repeat, ignoring case and accents, and each USDA food is saved once. Foods are hidden, never deleted,
  because recipes and plans use them.
- **USDA foods:** without *Branded*, and without the ones that miss one of the four values (an empty value isn't a 0).
  The calories are the nutrient 1008, or 2048, or 2047. Always per 100 g, also liquids. Only the name and the
  portions can change, and their values are never updated from the USDA.
- **The USDA's search** is apart from the user's list, only in English. Its key goes in a header, and what the user
  searches is never in the logs.
- **The USDA's random 400:** sometimes it answers 400 to a correct request, so a 400 is repeated at once, up to two more times. No
  other error is. A search or a food takes 5 seconds at most, with all its tries: then the one in progress is cancelled.
- **Units:** metric only. A food is measured per 100 g or per 100 ml, and has its own list of named
  portions ("1 cup = 240 ml"). A new measure is data, never code.
- **Labels:** the user types a label's amount and values as printed ("per 30 g"), and the backend converts
  them to 100 g or 100 ml. What was typed is what is saved, and the 100 are calculated each time.
- **Limits of a food**, only for typing mistakes: 1,000 kcal per 100 g or ml, and 110 g of nutrients per 100 g or 160 g
  per 100 ml. The calories are never compared with the nutrients: alcohol, fiber and sweeteners would fail.
- **Portions** are part of the food, without endpoints of their own. A plan or a record copies the amount, so changing
  a portion doesn't change the past. A recipe keeps the amount of its portions until it is saved again: then all of
  them are calculated with the food's current portions.
- **The unit of a food** (g or ml) can't change while some recipe (hidden ones too), the weekly plan or some day has it:
  60 g would become 60 ml.
- **Recipes** have ingredients and a number of servings, and are recorded by servings. A recipe can't
  contain another recipe. Each user has their own: hidden, never deleted, and with the same rule for the names as
  the foods. Cooked weight, cooking steps and notes are left out on purpose.
- **Ingredients of a recipe:** a food (the same one can repeat) with either an amount or a number of its portions. With
  portions, both the portions and the amount are saved. A hidden food stays in the recipes that have it, but can't be
  added to others.
- **The values of a recipe are never saved:** they are calculated from its foods, so correcting a food changes them at
  once. The values of an amount of food are only calculated in `NutrientCalculator`, which doesn't round until the end.
- **Weekly plan:** one per user, which repeats every week, from Monday to Sunday. It is saved one complete day at a time
  (`PlanDay`), an empty day is valid, and a day never saved has no row. A meal has foods (an amount or portions, like
  an ingredient) and recipes (servings, also half). It follows the rules of the recipes: its values are never
  saved, portions are calculated again when their day is saved, and what is hidden can only stay in the
  day that has it. The rules of a food in a recipe or in the plan are in `FoodAmounts`.
- **Exercises of the plan:** up to 10 a day, in order, each with its activity, level and minutes. Their calories use the
  last weight and are never saved; without a weight there are none. The target of the goal is shown next to them,
  never added or subtracted, because it doesn't include exercise.
- **Copying a day of the plan** replaces the complete days chosen, whatever their version, or none of them if there is an
  error. The amounts kept from the portions are copied as they are.
- **Meals:** four for each user (breakfast, lunch, dinner and snack), saved as data (`meal`) and created with the profile.
  The user can't change them yet. Without a profile there are no meals, so there is no plan.
- **Past days don't change.** A day copies the plan the first time it is opened, and a confirmed food saves
  its calories and nutrients at that moment. The resting calories use the last weight up to that day. The
  activity level of a day and the calories of a confirmed exercise are also kept.
- **Opening a day** (`PUT /days/{date}`) saves it with a copy of the plan, once: today or any past day, never a future one.
  A `GET` never opens it. A day opened and without answers is "not recorded" (`recorded`), so opening it by mistake doesn't
  change the averages. The plan can be copied again only while nothing is confirmed, skipped or added.
- **Answers of a day** (`DayItem` for foods and recipes, `DayExercise` for exercises, with the same rules in
  `DayAnswers`): each is pending, confirmed or skipped, and an answer can be taken back. The planned amount stays next
  to the real one. What the user adds is confirmed at once and can be deleted; what was planned can only be skipped.
  The version is in each item and not in the day, so quick answers to different items never conflict.
- **What a confirmed item saves:** the name of the food or recipe and its values, before applying the amount. Changing only the
  amount uses them; taking the answer back and confirming again takes the current ones. An item that isn't confirmed
  shows the current name and values, and can always be confirmed, also when its food or recipe is hidden. A portion keeps
  the size it had in the plan, also when the food changes it or removes it.
- **Calories of a day's exercise:** confirming it saves the MET and the kilos of its estimate, so changing only the
  minutes calculates it again with the same ones. Calories typed by the user replace the estimate and never change
  alone, also when the minutes change: the user types others, goes back to the estimate or takes the answer back.
  Without a weight up to that day there is no estimate, so they must be typed.
- **The watch in a day** is a number of the day (`DayRecord`), with its own version. It doesn't make the day recorded,
  because it says nothing about the planned foods, and copying the plan again keeps it. While the day has it, the
  exercises are shown but their calories aren't added (`exerciseKcal` is `null`).
- **Days that count:** a day enters the weekly average only if it has some confirmed food and no planned
  item without an answer. With the watch's calories, a planned exercise without an answer doesn't stop it, because its
  calories aren't used; the foods always need their answers. The current day never counts until it ends, and a day never
  opened is not recorded. The week shows how many days counted and warns about the others.
- **Balance** (`BalanceService`, `/balance`): eaten − burned, by day and by week. It only reads: it never opens a day and nothing
  calculated is saved. Each day uses its own activity level and goal, and the weight and the age of that day. "Today" is the
  day of the user's device, sent by the client.
- **Averages of a week:** eaten and target use the days that count. Burned and the difference only use the ones that also have
  a weight up to them, so a difference always compares the same days. The weight is the average of the ones recorded that week.
- **Weeks, not days:** conclusions are made by week (Monday to Sunday), because a single day says very
  little.
- **Weekly result:** on track, slower than the goal, faster than the goal or not enough data. When the goal
  is to maintain: on track, losing, gaining or not enough data. It compares the real change in weight
  with the goal, using up to the last 4 weeks. It needs at least 2 weeks with weights and 5 of 7 days
  that count in each. The details (`WeekResultCalculator`):
  - On track is up to half of the goal's speed away from it, and 150 g at most, both included. To maintain, 150 g up or
    down. Going in the opposite direction of the goal is slower.
  - The average weight belongs to the middle of its week, so the time between two weeks is always complete weeks.
  - They are 4 calendar weeks. One in the middle without enough data is left out, and its time still counts; the last one
    always needs its data.
  - Another type or speed restarts it: on a Monday from that week, on another day from the next one. Only other calories
    don't. The current week has no result, and a week without a goal neither.
- **Real burned:** the average eaten minus 1.1 kcal for each gram a week of change (it adds when the weight goes down). It doesn't
  depend on the goal. Each week has the same importance, whatever its days that count.
- **New target:** the one for the current goal with the real burned, only suggested from 100 kcal of difference with the current
  one, also when the week is on track. It is never below the lowest one that the goal accepts, which uses the estimate
  (`GoalService.lowestTarget`), so the user can always accept it. The balance never saves it.
  When the weight changes more than 900 g per week, up or down, there is no target: much of it can be water, so the real
  burned isn't reliable. The result of the week stays the same.
- **Strength training** counts for calories only by its minutes, because the Compendium doesn't use kilos.
  Its sets, repetitions and kilos are recorded to see the progress.
- **The backend calculates, the frontend displays.** Any exception needs the owner's approval.

### Health limits

The backend enforces them, both when it suggests a target and when the user changes it. Changing one needs
the owner's approval.

| Limit | Value | Source |
|---|---|---|
| Lowest daily target, women | 1,200 kcal | [Harvard Health](https://www.health.harvard.edu/staying-healthy/calorie-counting-made-easy) |
| Lowest daily target, men | 1,500 kcal | The same |
| Fastest change in weight | 900 g per week | [Harvard Health](https://www.health.harvard.edu/staying-healthy/calorie-deficit-explained-is-it-a-safe-sustainable-approach-to-weight-loss) (1 to 2 pounds, for losing weight) |
| Highest daily target | 6,000 kcal | Only catches typing mistakes |
| Age | 18 or older | The limits above are for adults |

### Technical

- **App name and code:** `myhealth`. The code is the token's `aud` and never changes. Base package
  `com.shk.myhealth`, organized by layer: `config/`, `controller/`, `service/`, `repository/`,
  `entity/`, `dto/request/`, `dto/response/`, `mapper/`, `exception/`, and `client/<name>/` for each service the app calls.
- **Clients of other services:** `client/usda/` has the client, the records it returns and the exception it throws. The client is
  a facade: the other service's JSON, codes and errors never leave the package.
- **Ports (local):** API `8083`, monitoring (actuator) `8093`, database `5434`. The web app uses `5175`
  and gatekeeper `8081`. The monitoring port is never public.
- **Settings:** production settings are environment variables, documented in the README. Required ones
  have **no defaults** in `application.properties`, so a deployment that forgets one fails at startup.
  The local values live in `application-local.properties` (profile `local`, set by `bootRun`).
- **Secrets:** the USDA key is only an environment variable. Locally it goes in `.env`, which git ignores.
- **Libraries arrive with the feature that uses them.**
- **Limits** of the accepted values (height, weight, age, calories, speed) are constants in
  `config/Limits.java`, never written in each class.
- **No Java formatter**, like the other backends (the owner's choice).
- **Language:** everything in code is English (names, comments, SQL, messages).
- **API:** versioned under `/api/v1/...`, thin controllers, business logic in services, pagination with
  `Pageable`, errors as RFC 9457 Problem Details with a stable `code` and its `args`. The backend writes
  only English and the frontend translates by `code`.
- **Errors:** `ResourceNotFoundException` → 404 (also when it belongs to another user),
  `BusinessRuleException` → 422, an old `version` → 409, an invalid body → 400 with `errors`.
- **Security:** an OAuth2 resource server that accepts only gatekeeper's tokens with `aud = myhealth` and
  the `USER` role. **Closed by default.** Services get the user id only from `CurrentUser.id()` (the
  token's `sub`), and user data is always queried with it. No passwords, emails or profiles of
  gatekeeper are stored here. `../../gatekeeper/gatekeeper-be/INTEGRATION.md` is the guide.
- **Database:** PostgreSQL, schema `myhealth`. No Flyway or Liquibase: the whole schema lives in
  `sql/script.sql`, edited in place, and Hibernate only validates it. Docker runs the script **only when
  the data volume is empty**, so a later change also needs a one-off SQL command in the PR.
  `docker compose down -v` deletes all the local data: only with the user's approval.
- **No logic in the database:** only tables, keys, `NOT NULL`, unique constraints, indexes and enum types.
  No triggers, functions or business `CHECK`s.
- **Numbers:** `BigDecimal` and `NUMERIC`, never `float` or `double`. Round only at the end, when building
  the response.
- **Dates:** timestamps are `TIMESTAMPTZ` in UTC. The day of a meal or an exercise is a `DATE`, with no time.
- **Logging:** `RequestLoggingFilter` gives each request an id (`X-Request-Id`) and writes one access line,
  without the query string. At INFO and above, **ids only, never health data** (weight, meals, exercise,
  profile). Never log tokens, the `Authorization` header or cookies, at any level. DEBUG and SQL values
  only with the `local` profile.
- **Monitoring:** actuator exposes `health`, `info` and `prometheus` on its own port.
- **Testing:** every class with logic has a simple unit test (JUnit 5 + Mockito), with its dependencies
  mocked. GitHub runs the tests on every pull request and on `main`.

## CRUD implementation

Every CRUD follows this pattern. The reference is the `Weight*` classes, and for what they don't have
(relations, `name` filter, computed values), mybudget-be's Accounts feature (the `Account*` classes in
`../../mybudget/mybudget-be`).
For a resource `Foo`:

### Entity (`entity/Foo.java`)

- `@Entity`, `@Table(name = "foo")`, `@EntityListeners(AuditingEntityListener.class)`.
- Id: `Long`, `@GeneratedValue(strategy = GenerationType.IDENTITY)` (identity columns).
- Plain getters and setters, no Lombok. No `equals`/`hashCode`/`toString` overrides.
- Column names come from the default naming strategy (`userId` → `user_id`); use `@Column`
  only for `updatable = false` or a `columnDefinition`.
- `userId` (`UUID`, `@Column(updatable = false)`) on user-owned tables.
- `@Version private long version;` on editable tables.
- Audit fields: `@CreatedDate @Column(updatable = false) Instant createdAt`,
  `@LastModifiedDate Instant updatedAt`, `@LastModifiedBy String updatedBy`. Getters only;
  `JpaAuditingConfig` fills them (`updatedBy` = current user id).
- Relations: `@ManyToOne(fetch = FetchType.LAZY, optional = ...)` with `@JoinColumn`; add
  `updatable = false` when the value is fixed after creation.
- Enums: Java enum in `entity/`, mapped to the PostgreSQL enum with
  `@Enumerated(EnumType.STRING)`, `@JdbcType(PostgreSQLEnumJdbcType.class)` and
  `@Column(columnDefinition = "<pg_enum_name>")`.
- Soft delete: `boolean active = true`. No hard delete unless the feature asks for it.
- Map only the columns the feature uses (`ddl-auto=validate` ignores unmapped columns).

### Repository (`repository/FooRepository.java`)

- `extends JpaRepository<Foo, Long>`, derived query methods.
- User-owned data is **always** queried with the user: `findByIdAndUserId`, and the list as
  one `default Page<Foo> search(UUID userId, <filters>..., Pageable)` method that builds a
  Specification (`extends JpaSpecificationExecutor<Foo>`) with the user plus each non-null
  filter (see mybudget-be's `AccountRepository.search`). Every list has an optional `name` filter: part of
  the name, ignoring case and accents
  (`TextSearch.contains("name", name)`, which also escapes `%`, `_` and `\` so they match
  literally; never build the `LIKE` pattern by hand). A Specification keeps unknown `sort`
  properties a 400; a JPQL `@Query` would turn them into a 500.
- Relations included in every response are loaded in the same query with
  `@EntityGraph(attributePaths = "...")` (no N+1); for the list, on an overridden
  `findAll(Specification<Foo>, Pageable)`.
- Collections in a paged list (e.g. a meal's foods) load lazily in batches
  (`hibernate.default_batch_fetch_size=100`), never with a fetch join or `@EntityGraph`: a
  fetch join on a collection can't be paged in the database.
- Computed values (sums, totals) use a native query (schema-qualified, `myhealth.table`)
  for **all rows of the page at once**, returning an interface projection
  (`repository/FooSomething.java`). Never one query per row.

### DTOs (`dto/request/`, `dto/response/`) and mapper (`mapper/`)

- Records: `FooCreateRequest`, `FooUpdateRequest` and one small request per single-field
  action (e.g. `FooActiveRequest`) in `dto/request/`; `FooResponse` in `dto/response/`.
- Bean Validation on requests (`@NotBlank`, `@NotNull`, `@Size` matching the column length).
- Update and action requests carry `@NotNull Long version`.
- Fields fixed after creation are only in the create request.
- Optional text fields: blank becomes `null` in the request record's compact constructor
  (`brand = brand == null || brand.isBlank() ? null : brand;`), tested in `FooRequestsTest`.
- References in requests use a natural key when there is one, otherwise the id; responses embed
  the related object, not only its id.
- Mapper: MapStruct interface `FooMapper` in `mapper/`, `toResponse`, `toEntity(CreateRequest)`
  and `update(UpdateRequest, @MappingTarget Foo)`. Explicitly `ignore` id, userId, relations,
  `active` and `version` on `toEntity`/`update`; the request's version is never copied.
  Reuse other mappers with `uses = ...` and `injectionStrategy = InjectionStrategy.CONSTRUCTOR`.
  Extra values (e.g. a computed total) are additional `toResponse` parameters.

### Service (`service/FooService.java`)

- `@Service`, `@Transactional(readOnly = true)` on the class, `@Transactional` on writes.
  Constructor injection.
- User from `CurrentUser`; a missing or other user's resource →
  `ResourceNotFoundException("Foo", id)` (404).
- Invalid references or broken business rules →
  `new BusinessRuleException("<resource>.<problem>", "<English message>", Map.of(<args>))`
  (422), e.g. `food.unknown` with `foodId`. Unique values
  (e.g. names) are checked with an `exists...` query before saving, so the user gets a clear
  422; the database constraint stays as the safety net (409).
- `create`: map, set `userId`, relations and `active = true`, `save`.
- `update` and actions: load with the user, **check the version explicitly**
  (`if (entity.getVersion() != request.version()) throw new
  ObjectOptimisticLockingFailureException(Foo.class, id)` → 409), apply changes, then
  `saveAndFlush` so the response carries the new version.
- `list(filters..., Pageable)` returns `Page<FooResponse>`; a blank `name` means no name
  filter (strip it, pass `null`). Computed values are fetched once
  for the page and merged (default when missing, with the column's scale).

### Controller (`controller/FooController.java`)

- `@RestController`, `@RequestMapping("/api/v1/foos")`, thin: only calls the service.
- Endpoints:
  - `GET /foos` → `PagedModel<FooResponse>` (`new PagedModel<>(page)`), `@SortDefault`
    for the default sort (not `@PageableDefault`, which overrides the page size). Optional
    filters as `@RequestParam(required = false)`, always including `name`.
  - `GET /foos/{id}`
  - `POST /foos` → `@ResponseStatus(HttpStatus.CREATED)`
  - `PUT /foos/{id}` → full update of the editable fields, with version.
  - `PATCH /foos/{id}/<field>` → single-field actions (e.g. `/active` to close/reopen).
  - No `DELETE` when the resource is soft deleted.
- `@Valid @RequestBody` on bodies. Errors come out as Problem Details through
  `GlobalExceptionHandler`.

### Tests (`src/test/...`, same package as the class)

- `FooServiceTest`: `@ExtendWith(MockitoExtension.class)`, `@Mock` dependencies,
  `@InjectMocks` service; `lenient()` for the shared `CurrentUser` stub. Cover list (with and
  without filters, empty page), get (found / not found), create (ok / invalid reference),
  update and actions (ok / stale version → conflict, nothing saved). When the service also
  takes `MyhealthProperties` (a record: a mock can't give real values), drop `@InjectMocks`
  and build it in `@BeforeEach` with a real instance (see mybudget-be's
  `CategoryServiceTest`).
- `FooControllerTest`: `ControllerTestSupport.mockMvc(new FooController(service))` with a
  mocked service (standalone MockMvc with the real `GlobalExceptionHandler` and `Pageable`
  support); check status codes, JSON fields, defaults of
  the query params, `400` with `errors` on invalid bodies, and one mapped exception (e.g. 404).
- `FooMapperTest`: `new FooMapperImpl(mockedOtherMapper)` (or `Mappers.getMapper` when it
  uses no other mapper); check mapped fields and that ignored fields are never copied.

### Finishing the feature

1. `./gradlew test` passes.
2. Run the app against the Docker database (`./gradlew bootRun`): it must start
   (`ddl-auto=validate` checks the mapping). Call every endpoint (with an access token, see
   the README), including the error cases (401, 404, 409, 422, 400), and check that another
   user can't reach the data. Delete any test data afterwards. On Windows (Git Bash), curl sends
   non-ASCII text (e.g. `Habitación`) in the Windows code page and the API answers
   `400 request.invalid`: send such bodies as UTF-8 from a file
   (`--data-binary @body.json`).
3. Update `FRONTEND.md`: endpoints, request/response shapes, UI rules, and
   every new error code (and any new field rule code) in the error codes tables.
4. Add the new endpoints to the Postman collection
   (`postman/myhealth.postman_collection.json`, one folder per resource, URLs with
   `{{baseUrl}}`) and to `postman/curl.md`.
