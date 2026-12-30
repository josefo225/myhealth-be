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
- [ ] **Database script:** the schema `myhealth` in one file, `sql/script.sql`, run by Docker when the
      data volume is empty. The local volume already exists and is empty, so it is created again in
      this feature (with the owner's approval).
- [ ] **Login with gatekeeper:** the app accepts only gatekeeper's tokens for `myhealth` with the role
      `USER`, and reads the user's id from them. Closed by default. Needs the application registered in
      gatekeeper.
- [ ] **Profile, goal and weight:** height, birth date, sex and activity level. The goal (lose, maintain
      or gain weight). The app suggests a daily calorie target from both, and the user can change it.
      The weight is recorded over time, for example once a week. The first endpoints, so the error
      handling and the API contract (`FRONTEND.md`) start here.
      - To decide: how the target is calculated, and its safe limits.
- [ ] **Foods:** search in the USDA's FoodData Central and save the chosen food in the app, with its
      calories, protein, carbohydrates and fat. The user can also add their own foods, and rename any.
      The USDA key is a secret: only in an environment variable, never in the repository.
      - To decide: portions and units, and which USDA collections to search.
- [ ] **Exercises:** the exercises the user does, with their intensity (MET) from the Compendium of
      Physical Activities. Calories are estimated from the MET, the minutes and the weight. The
      Compendium asks to be cited and not to have its values changed.
      - To decide: how strength training is recorded.
- [ ] **Weekly plan:** the meals (foods and portions) and the exercises of each day of the week.
      - To decide: the names of the meals, and what happens to past days when the plan changes.
- [ ] **Daily record:** each day starts from the plan. The user confirms, changes the portion or the
      minutes, skips, or adds something not planned. Only what is confirmed counts. The estimated
      calories of an exercise can be corrected, for example with a watch's number.
- [ ] **Daily balance and weekly comparison:** calories eaten, burned by the body alone and burned with
      exercise. By week: the average eaten and burned, the change in weight, and a short result against
      the goal and the target. Numbers and a comparison, never medical advice.
      - To decide: how to avoid counting energy twice. A MET already includes the energy of resting,
        and an activity level can already include the exercise.

## Phase 2: extras

In any order the owner chooses.

- [ ] **Water**
- [ ] **Sleep**
- [ ] **Medicines**
- [ ] **Photos** of the meals
- [ ] **Reminders**
- [ ] **Watches and other apps:** read the exercise and the weight from them.
- [ ] **Packaged products:** Open Food Facts, by barcode. It fits the mobile app's camera. It limits the
      requests per minute, its license asks for attribution, and it doesn't guarantee its data.
