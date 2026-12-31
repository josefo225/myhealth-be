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
- [ ] **Foods:** search in the USDA's FoodData Central (all its collections except *Branded*) and save the
      chosen food in the app, with its calories, protein, carbohydrates and fat. The user can also add
      their own foods, typing the label's amount and values as printed, and rename any. Each food is
      measured per 100 g or 100 ml and has its own named portions ("1 slice = 30 g"). The USDA key is a
      secret: only in an environment variable, never in the repository.
- [ ] **Recipes:** a dish made of several foods, with its number of servings. Its calories and nutrients
      are calculated from the ingredients. It is planned and recorded by servings, like any other food.
- [ ] **Exercises:** about 20 common activities, with their intensity (MET) from the Compendium of
      Physical Activities. Calories are estimated from the MET, the minutes and the weight. Strength
      training is one of them, recorded by minutes. The Compendium asks to be cited and not to have its
      values changed.
      - To decide: the rest of the list (it includes at least walking, running, cycling and strength
        training), and how the speed or effort is chosen.
- [ ] **Weekly plan:** one plan that repeats every week, from Monday to Sunday: the meals (foods, recipes
      and portions) and the exercises of each day. Four meals, saved as data for each user: breakfast,
      lunch, dinner and snack.
- [ ] **Daily record:** a day copies the plan the first time it is opened. The user confirms, changes the
      portion or the minutes, skips, or adds something not planned. Only what is confirmed counts. The
      active calories of a watch can be typed for each day, the same day or later, and replace the
      estimates of that day. The estimated calories of one exercise can also be corrected.
- [ ] **Daily balance and weekly comparison:** calories eaten and burned each day. By week: the average
      eaten and burned, the days not recorded (with a warning), the change in weight and the result: on
      track, slower than the goal, faster than the goal or not enough data. After two weeks of records it
      suggests a new target from the real average burned. Numbers and a comparison, never medical advice.
      - To decide: the difference from the goal that still counts as on track.
- [ ] **Body measurements:** the user chooses in the profile what to track besides the weight: the values
      of a smart scale (body fat...) or skinfolds measured with a caliper. Each one is recorded by date. The
      app calculates the BMI, and the body fat from the skinfolds with Jackson-Pollock. Its versions of 3
      and 7 skinfolds are two separate methods: the user chooses one or both. Results of different methods
      are never mixed.
      - To decide: which values of the scale, and if body measures (waist...) are included.
- [ ] **Strength log:** the exercises of a strength session (bench press, squat...) with the repetitions
      and kilos of each set, so the history doesn't depend on a gym app. The volume is calculated. A list
      of about 50 gym exercises, and the user can add their own.
      - To decide: exercises without weight or by time, and if the weekly plan includes the routine.

## Phase 2: extras

In any order the owner chooses.

- [ ] **Custom meals:** add, rename and reorder the meals of the day.
- [ ] **Water**
- [ ] **Sleep**
- [ ] **Medicines**
- [ ] **Photos** of the meals
- [ ] **Reminders**
- [ ] **Watches and other apps:** read the active calories, the exercise and the weight from them. The
      Apple Watch goes first. Its data probably needs the iPhone app (to check).
- [ ] **Feedback from Claude:** an API that lets Claude read the user's data (meals, exercise, weight and
      goal) and say what could change in the diet.
      - To decide: how Claude connects and logs in, which data it can read and if it only reads, and how it
        fits with "never medical advice".
- [ ] **Packaged products:** Open Food Facts, by barcode. It fits the mobile app's camera. It limits the
      requests per minute, its license asks for attribution, and it doesn't guarantee its data.
