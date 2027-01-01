# Features

Work on one feature at a time, in the order listed. A new idea goes into Phase 2 (or into Phase 1
only if its goal can't be met without it) and waits for its turn.

Status: `[ ]` todo · `[~]` in progress · `[x]` done

Each feature starts with its own questions (Grill Me). The points under *To decide* are the first ones.

## Phase 1: does the diet need a change?

The goal: record what was eaten and the exercise done, compare the calories in and out, and see each
week, together with the weight, if the diet needs a change.

- [x] **Project setup:** Java 25, Spring Boot 4.2 and Gradle with version catalog. API on `8083`,
      monitoring on `8093`, PostgreSQL 18 in Docker on `5434`. Request ids and access log, with their
      test. Automatic tests on GitHub. The documents of the repository.
- [x] **Database script:** `sql/script.sql` with only the schema `myhealth`, run by Docker when the data
      volume is empty. Each later feature adds its own tables to it.
- [x] **Login with gatekeeper:** the app accepts only gatekeeper's tokens for `myhealth` with the role
      `USER`, and reads the user's id from them. Closed by default. Needs the application registered in
      gatekeeper first (a feature of myhealth-ui).
- [x] **Profile and weight:** height, birth date, sex and activity level (daily life only, without
      exercise). The weight is recorded over time, at most once a day. The first endpoints, so the error
      handling and the API contract (`FRONTEND.md`) start here.
- [x] **Goal and calorie target:** the goal (lose, maintain or gain weight), with an optional speed in grams
      per week. The app suggests a daily calorie target from the profile, the weight and the goal, inside
      the health limits. The user accepts it or changes it, and it stays until they change it again. Each
      change of goal is saved with its date.
- [x] **Machine measurements:** the user chooses their machines in the profile (InBody, SmartBody or
      another one), and records what the machine printed together with the weight of the day. The app says
      which fields each machine has, and calculates the BMI and the percentages. Each value has one history
      with all the machines, and each point says its machine.
- [x] **Skinfolds and tape measures:** skinfolds measured with a caliper, and body measures with a tape
      (waist, hips, arm...), each in its own table and also chosen in the profile. A skinfold session is one
      record, at most one per day, with one number per fold in mm, and doesn't need a weight. The app
      calculates the body fat with Jackson-Pollock. Its versions of 3 and 7 skinfolds are two separate
      methods: the user chooses one or both. Only the folds are saved, so a correction in the profile fixes
      the past, and the age is the one on that day. Fat and lean mass are shown in kilos and percent, with
      the last weight up to that day. A user outside the ages of the studies gets the result marked as less
      reliable. The tape has 13 measures.
- [x] **Foods:** search in the USDA's FoodData Central (all its collections except *Branded*) and save the
      chosen food in the app, with its calories, protein, carbohydrates and fat. The user can also add
      their own foods, typing the label's amount and values as printed, and rename any. Each food is
      measured per 100 g or 100 ml and has its own named portions ("1 slice = 30 g"). The USDA key is a
      secret: only in an environment variable, never in the repository.
- [x] **Recipes:** a dish made of several foods, with its number of servings. Its calories and nutrients
      are calculated from the ingredients. It is planned and recorded by servings, like any other food.
- [x] **Exercises:** 23 common activities with their levels, each one with its intensity (MET) from the Compendium of
      Physical Activities. Calories are estimated from the MET, the minutes and the weight. Strength
      training is one of them, recorded by minutes. The Compendium asks to be cited and not to have its
      values changed.
- [x] **Weekly plan:** one plan that repeats every week, from Monday to Sunday: the meals (foods, recipes
      and portions) and the exercises of each day. Four meals, saved as data for each user: breakfast,
      lunch, dinner and snack.
- [ ] **Daily record:** a day copies the plan the first time it is opened. The user confirms, changes the
      portion or the minutes, skips, or adds something not planned. Only what is confirmed counts. The
      active calories of a watch can be typed for each day, the same day or later, and replace the
      estimates of that day. The estimated calories of one exercise can also be corrected.
      - Done: the meals.
      - Missing: the planned exercises, correcting their calories, and the active calories of the watch. A day opened
        before that doesn't get planned exercises.
- [ ] **Daily balance and weekly comparison:** calories eaten and burned each day. By week: the average
      eaten and burned, the days not recorded (with a warning), the change in weight and the result: on
      track, slower than the goal, faster than the goal or not enough data. After two weeks of records it
      suggests a new target from the real average burned. Numbers and a comparison, never medical advice.
      - To decide: the difference from the goal that still counts as on track.
- [ ] **Strength log:** the exercises of a strength session (bench press, squat...) with the repetitions
      and kilos of each set, so the history doesn't depend on a gym app. The volume is calculated. A list
      of about 50 gym exercises, and the user can add their own.
      - To decide: exercises without weight or by time, and if the weekly plan includes the routine.
- [ ] **A package for the clients of other services** (no change for the user): `UsdaClient` and `UsdaFood` move from
      `service/` to `client/usda/`. The client is the facade: it hides the USDA's JSON, and the services only see
      its methods and `UsdaFood`. `UsdaFoodService` stays in `service/`. The list of packages in `CLAUDE.md`
      changes too.

## Phase 2: extras

In any order the owner chooses.

- [ ] **Connection with Claude:** an API that lets Claude read the user's data (meals, exercise, weight and
      goal) and say what could change in the diet. Claude also saves measures: it reads the result of an
      InBody or SmartBody (photo or PDF) and calls the API to fill them in.
      - To decide: how Claude connects and logs in, which data it can read and save, and how it fits with
        "never medical advice".
- [ ] **Custom meals:** add, rename and reorder the meals of the day.
- [ ] **Quick entry:** a meal with only a name and calories.
- [ ] **Water**
- [ ] **Sleep**
- [ ] **Medicines**
- [ ] **Photos** of the meals
- [ ] **Reminders**
- [ ] **Watches and other apps:** read the active calories, the exercise and the weight from them. The
      Apple Watch goes first. Its data probably needs the iPhone app (to check).
- [ ] **Packaged products:** Open Food Facts, by barcode. It fits the mobile app's camera. It limits the
      requests per minute, its license asks for attribution, and it doesn't guarantee its data.
- [ ] **Pounds instead of kilos:** the user chooses the unit of their weight.
      - To decide: if the backend or only the web app converts, which values it covers (body weight, goal, machines,
        strength log), if centimeters and feet go with it, and how to round so a value never changes alone.
