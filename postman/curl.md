# myhealth — curl requests

The same requests as `myhealth.postman_collection.json`. Every call needs a gatekeeper access token (10
minutes). Get one with Postman (setup in the [README](../README.md#login-gatekeeper)), copy it and set it
in the terminal:

```bash
TOKEN=eyJ...
```

On Windows (Git Bash), `-d '...'` sends accented text in the Windows code page and the API answers `400`.
Put such bodies in a UTF-8 file and send it with `--data-binary @body.json`.

## Profile

```bash
# Get the profile (404 until it is created)
curl -H "Authorization: Bearer $TOKEN" http://localhost:8083/api/v1/profile

# Create it (sex: MALE, FEMALE; activityLevel: MOSTLY_SITTING, LIGHT_MOVEMENT, ON_YOUR_FEET, PHYSICAL_WORK)
curl -H "Authorization: Bearer $TOKEN" -X POST http://localhost:8083/api/v1/profile \
  -H "Content-Type: application/json" \
  -d '{"heightCm": 175.5, "birthDate": "1990-05-20", "sex": "MALE", "activityLevel": "LIGHT_MOVEMENT", "machines": ["INBODY"], "skinfoldMethods": ["JACKSON_POLLOCK_3"], "tapeMeasures": true}'

# Update it (all the fields and the version you loaded)
curl -H "Authorization: Bearer $TOKEN" -X PUT http://localhost:8083/api/v1/profile \
  -H "Content-Type: application/json" \
  -d '{"heightCm": 175.5, "birthDate": "1990-05-20", "sex": "MALE", "activityLevel": "ON_YOUR_FEET", "machines": [], "skinfoldMethods": [], "tapeMeasures": false, "version": 0}'
```

## Machines

```bash
# List the machines and the fields of each one
curl -H "Authorization: Bearer $TOKEN" http://localhost:8083/api/v1/machines
```

## Weights

```bash
# List weights, newest first (all optional: from, to, onlyWithComposition, page, size, sort)
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8083/api/v1/weights?from=2026-01-01&to=2026-01-31&onlyWithComposition=false&page=0&size=20&sort=date,desc"

# Get a weight
curl -H "Authorization: Bearer $TOKEN" http://localhost:8083/api/v1/weights/1

# Create a weight (one per day)
curl -H "Authorization: Bearer $TOKEN" -X POST http://localhost:8083/api/v1/weights \
  -H "Content-Type: application/json" -d '{"date": "2026-01-05", "kilos": 80.55}'

# Create a weight with the values of a machine (fatKilos or fatPercent; the others are optional)
curl -H "Authorization: Bearer $TOKEN" -X POST http://localhost:8083/api/v1/weights \
  -H "Content-Type: application/json" \
  -d '{"date": "2026-01-06", "kilos": 80, "composition": {"machine": "SMARTBODY", "fatKilos": 20, "fatFreeKilos": 55, "waterLiters": 40.3}}'

# Update a weight (all the fields and the version you loaded; without composition, it is removed)
curl -H "Authorization: Bearer $TOKEN" -X PUT http://localhost:8083/api/v1/weights/1 \
  -H "Content-Type: application/json" -d '{"date": "2026-01-05", "kilos": 80.25, "version": 0}'

# Delete a weight
curl -H "Authorization: Bearer $TOKEN" -X DELETE http://localhost:8083/api/v1/weights/1
```

## Skinfolds

```bash
# List the methods and the folds each one needs
curl -H "Authorization: Bearer $TOKEN" http://localhost:8083/api/v1/skinfold-methods

# List sessions, newest first (all optional: from, to, page, size, sort)
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8083/api/v1/skinfolds?from=2026-01-01&to=2026-01-31&page=0&size=20&sort=date,desc"

# Get a session
curl -H "Authorization: Bearer $TOKEN" http://localhost:8083/api/v1/skinfolds/1

# Create a session (one per day, in mm; all the folds of at least one method)
curl -H "Authorization: Bearer $TOKEN" -X POST http://localhost:8083/api/v1/skinfolds \
  -H "Content-Type: application/json" \
  -d '{"date": "2026-01-05", "folds": {"chestMm": 20, "abdomenMm": 20, "thighMm": 20}}'

# Update a session (all the fields and the version you loaded)
curl -H "Authorization: Bearer $TOKEN" -X PUT http://localhost:8083/api/v1/skinfolds/1 \
  -H "Content-Type: application/json" \
  -d '{"date": "2026-01-05", "folds": {"chestMm": 19.5, "abdomenMm": 20, "thighMm": 20}, "version": 0}'

# Delete a session
curl -H "Authorization: Bearer $TOKEN" -X DELETE http://localhost:8083/api/v1/skinfolds/1
```

## Tape measures

```bash
# List records, newest first (all optional: from, to, page, size, sort)
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8083/api/v1/tape-measures?from=2026-01-01&to=2026-01-31&page=0&size=20&sort=date,desc"

# Get a record
curl -H "Authorization: Bearer $TOKEN" http://localhost:8083/api/v1/tape-measures/1

# Create a record (one per day, in cm; at least one measure)
curl -H "Authorization: Bearer $TOKEN" -X POST http://localhost:8083/api/v1/tape-measures \
  -H "Content-Type: application/json" \
  -d '{"date": "2026-01-05", "measures": {"waistCm": 85.5, "hipsCm": 98}}'

# Update a record (all the fields and the version you loaded)
curl -H "Authorization: Bearer $TOKEN" -X PUT http://localhost:8083/api/v1/tape-measures/1 \
  -H "Content-Type: application/json" \
  -d '{"date": "2026-01-05", "measures": {"waistCm": 85, "hipsCm": 98}, "version": 0}'

# Delete a record
curl -H "Authorization: Bearer $TOKEN" -X DELETE http://localhost:8083/api/v1/tape-measures/1
```

## Foods

```bash
# List foods by name (all optional: name, active=false for the hidden ones, page, size, sort)
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8083/api/v1/foods?name=bread&active=true&page=0&size=20&sort=name"

# Get a food
curl -H "Authorization: Bearer $TOKEN" http://localhost:8083/api/v1/foods/1

# Create a food with the values of its label (unit: G, ML)
curl -H "Authorization: Bearer $TOKEN" -X POST http://localhost:8083/api/v1/foods \
  -H "Content-Type: application/json" \
  -d '{"name": "Bread", "unit": "G", "amount": 30, "nutrients": {"kcal": 120, "proteinGrams": 3, "carbsGrams": 20.5, "fatGrams": 2.5}, "portions": [{"name": "1 slice", "amount": 30}]}'

# Update a food (all the fields and the version you loaded; in a USDA food, only the name and the portions can change)
curl -H "Authorization: Bearer $TOKEN" -X PUT http://localhost:8083/api/v1/foods/1 \
  -H "Content-Type: application/json" \
  -d '{"name": "White bread", "unit": "G", "amount": 30, "nutrients": {"kcal": 120, "proteinGrams": 3, "carbsGrams": 20.5, "fatGrams": 2.5}, "portions": [], "version": 0}'

# Hide a food (active true shows it again)
curl -H "Authorization: Bearer $TOKEN" -X PATCH http://localhost:8083/api/v1/foods/1/active \
  -H "Content-Type: application/json" -d '{"active": false, "version": 1}'
```

## USDA foods

```bash
# Search the USDA, in English (page from 0)
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8083/api/v1/usda-foods?query=banana&page=0"

# Save one in the user's foods (name optional)
curl -H "Authorization: Bearer $TOKEN" -X POST http://localhost:8083/api/v1/usda-foods/173944/save \
  -H "Content-Type: application/json" -d '{"name": "Banana"}'
```

## Recipes

```bash
# List recipes by name (all optional: name, active=false for the hidden ones, page, size, sort)
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8083/api/v1/recipes?name=toast&active=true&page=0&size=20&sort=name"

# Get a recipe with its ingredients
curl -H "Authorization: Bearer $TOKEN" http://localhost:8083/api/v1/recipes/1

# Create a recipe (each ingredient: an amount in the food's unit, or a portion of the food)
curl -H "Authorization: Bearer $TOKEN" -X POST http://localhost:8083/api/v1/recipes \
  -H "Content-Type: application/json" \
  -d '{"name": "Toast", "servings": 2, "ingredients": [{"foodId": 1, "portion": {"name": "1 slice", "quantity": 2}}, {"foodId": 1, "amount": 10}]}'

# Update a recipe (all the fields and the version you loaded)
curl -H "Authorization: Bearer $TOKEN" -X PUT http://localhost:8083/api/v1/recipes/1 \
  -H "Content-Type: application/json" \
  -d '{"name": "Toast", "servings": 1, "ingredients": [{"foodId": 1, "amount": 60}], "version": 0}'

# Hide a recipe (active true shows it again)
curl -H "Authorization: Bearer $TOKEN" -X PATCH http://localhost:8083/api/v1/recipes/1/active \
  -H "Content-Type: application/json" -d '{"active": false, "version": 1}'
```

## Weekly plan

```bash
# Get the complete week
curl -H "Authorization: Bearer $TOKEN" http://localhost:8083/api/v1/plan

# Save a complete day (the version you loaded; null if the day was never saved)
curl -H "Authorization: Bearer $TOKEN" -X PUT http://localhost:8083/api/v1/plan/MONDAY \
  -H "Content-Type: application/json" \
  -d '{"meals": [{"mealId": 1, "items": [{"foodId": 1, "amount": 60}, {"recipeId": 1, "servings": 0.5}]}],
       "exercises": [{"exercise": "RUNNING", "level": "KMH_10", "minutes": 30}], "version": null}'

# Copy a day to other ones, which are replaced
curl -H "Authorization: Bearer $TOKEN" -X POST http://localhost:8083/api/v1/plan/MONDAY/copy \
  -H "Content-Type: application/json" -d '{"days": ["TUESDAY", "FRIDAY"]}'
```

## Daily record

```bash
# Open a day: the first time it copies the plan
curl -H "Authorization: Bearer $TOKEN" -X PUT http://localhost:8083/api/v1/days/2026-01-05

# Get a day that was opened
curl -H "Authorization: Bearer $TOKEN" http://localhost:8083/api/v1/days/2026-01-05

# Confirm an item with another amount (without it, the planned one). SKIPPED skips it, and PENDING takes the answer back
curl -H "Authorization: Bearer $TOKEN" -X PUT http://localhost:8083/api/v1/days/2026-01-05/items/1 \
  -H "Content-Type: application/json" -d '{"status": "CONFIRMED", "amount": 90, "version": 0}'

# The same answer for several items, for example a whole meal
curl -H "Authorization: Bearer $TOKEN" -X PATCH http://localhost:8083/api/v1/days/2026-01-05/items \
  -H "Content-Type: application/json" \
  -d '{"status": "CONFIRMED", "items": [{"id": 1, "version": 0}, {"id": 2, "version": 0}]}'

# Add something that wasn't planned
curl -H "Authorization: Bearer $TOKEN" -X POST http://localhost:8083/api/v1/days/2026-01-05/items \
  -H "Content-Type: application/json" -d '{"mealId": 1, "item": {"foodId": 2, "amount": 5}}'

# Delete something added
curl -H "Authorization: Bearer $TOKEN" -X DELETE "http://localhost:8083/api/v1/days/2026-01-05/items/3?version=0"

# Confirm an exercise with other minutes, or with calories typed by the user ("kcal"). "estimate": true goes back
curl -H "Authorization: Bearer $TOKEN" -X PUT http://localhost:8083/api/v1/days/2026-01-05/exercises/1 \
  -H "Content-Type: application/json" -d '{"status": "CONFIRMED", "minutes": 45, "version": 0}'

# The same answer for several exercises
curl -H "Authorization: Bearer $TOKEN" -X PATCH http://localhost:8083/api/v1/days/2026-01-05/exercises \
  -H "Content-Type: application/json" -d '{"status": "CONFIRMED", "items": [{"id": 2, "version": 0}]}'

# Add an exercise that wasn't planned ("kcal" is optional)
curl -H "Authorization: Bearer $TOKEN" -X POST http://localhost:8083/api/v1/days/2026-01-05/exercises \
  -H "Content-Type: application/json" -d '{"exercise": "YOGA", "level": "HATHA", "minutes": 60}'

# Delete an added exercise
curl -H "Authorization: Bearer $TOKEN" -X DELETE "http://localhost:8083/api/v1/days/2026-01-05/exercises/3?version=0"

# Type the active calories of the watch, and remove them
curl -H "Authorization: Bearer $TOKEN" -X PUT http://localhost:8083/api/v1/days/2026-01-05/watch \
  -H "Content-Type: application/json" -d '{"activeKcal": 650, "version": 0}'
curl -H "Authorization: Bearer $TOKEN" -X DELETE "http://localhost:8083/api/v1/days/2026-01-05/watch?version=1"

# Copy the plan again, while the day has no answers
curl -H "Authorization: Bearer $TOKEN" -X POST http://localhost:8083/api/v1/days/2026-01-05/copy-plan
```

## Exercises

```bash
# List the exercises with their levels
curl -H "Authorization: Bearer $TOKEN" http://localhost:8083/api/v1/exercises

# Estimate the calories (saves nothing; needs a profile and a weight up to that date)
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8083/api/v1/exercises/estimate?exercise=RUNNING&level=KMH_10&minutes=30&date=2026-01-10"
```

## Strength exercises

```bash
# List all of them: the fixed ones and the user's own ones (hidden ones too)
curl -H "Authorization: Bearer $TOKEN" http://localhost:8083/api/v1/strength-exercises

# Create an own one
curl -H "Authorization: Bearer $TOKEN" -X POST http://localhost:8083/api/v1/strength-exercises \
  -H "Content-Type: application/json" -d '{"name": "Zercher squat", "muscleGroup": "LEGS", "type": "WEIGHT"}'

# Change an own one (all the fields and the version you loaded)
curl -H "Authorization: Bearer $TOKEN" -X PUT http://localhost:8083/api/v1/strength-exercises/1 \
  -H "Content-Type: application/json" -d '{"name": "Front-loaded squat", "muscleGroup": "LEGS", "type": "WEIGHT", "version": 0}'

# Hide an own one (active true shows it again)
curl -H "Authorization: Bearer $TOKEN" -X PATCH http://localhost:8083/api/v1/strength-exercises/1/active \
  -H "Content-Type: application/json" -d '{"active": false, "version": 1}'
```

## Strength sessions

```bash
# List the sessions, newest first
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8083/api/v1/strength-sessions?page=0&size=20"

# Create today's session, empty
curl -H "Authorization: Bearer $TOKEN" -X PUT "http://localhost:8083/api/v1/strength-sessions/$(date +%F)"

# The same with the exercises of another day, as not done
curl -H "Authorization: Bearer $TOKEN" -X PUT "http://localhost:8083/api/v1/strength-sessions/$(date +%F)?copyFrom=2026-01-05"

# Get a session
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8083/api/v1/strength-sessions/$(date +%F)"

# Add a fixed exercise, or an own one with {"ownExerciseId": 1}
curl -H "Authorization: Bearer $TOKEN" -X POST "http://localhost:8083/api/v1/strength-sessions/$(date +%F)/exercises" \
  -H "Content-Type: application/json" -d '{"exercise": "BENCH_PRESS"}'

# Save all the sets of an exercise (10 is its id in the session, and the version is its own)
curl -H "Authorization: Bearer $TOKEN" -X PUT "http://localhost:8083/api/v1/strength-sessions/$(date +%F)/exercises/10/sets" \
  -H "Content-Type: application/json" \
  -d '{"sets": [{"kilos": 60, "repetitions": 8, "warmUp": false, "done": true}], "version": 0}'

# Change the order of the exercises (all their ids)
curl -H "Authorization: Bearer $TOKEN" -X PUT "http://localhost:8083/api/v1/strength-sessions/$(date +%F)/order" \
  -H "Content-Type: application/json" -d '{"exerciseIds": [11, 10]}'

# Remove an exercise, with its version
curl -H "Authorization: Bearer $TOKEN" -X DELETE "http://localhost:8083/api/v1/strength-sessions/$(date +%F)/exercises/10?version=1"

# Delete the session with everything in it, with the version of the session
curl -H "Authorization: Bearer $TOKEN" -X DELETE "http://localhost:8083/api/v1/strength-sessions/$(date +%F)?version=5"

# The history of an exercise (or ownExerciseId=1) since a day
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8083/api/v1/strength-exercises/history?exercise=BENCH_PRESS&from=2026-01-01"
```

## Goals

```bash
# Suggest a target; saves nothing (type: LOSE, MAINTAIN, GAIN; gramsPerWeek optional, never with MAINTAIN)
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8083/api/v1/goals/suggestion?type=LOSE&gramsPerWeek=250"

# Create a goal that starts today (or replace today's)
curl -H "Authorization: Bearer $TOKEN" -X POST http://localhost:8083/api/v1/goals \
  -H "Content-Type: application/json" \
  -d "{\"type\": \"LOSE\", \"gramsPerWeek\": 250, \"targetKcal\": 2310, \"startDate\": \"$(date +%F)\"}"

# Get the current goal
curl -H "Authorization: Bearer $TOKEN" http://localhost:8083/api/v1/goals/current

# List goals, newest first (all optional: page, size, sort)
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8083/api/v1/goals?page=0&size=20&sort=startDate,desc"
```

## Balance

```bash
# What was eaten and burned in a day. "today" is always the current date
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8083/api/v1/balance/days/2026-01-05?today=$(date +%F)"

# The weeks, newest first
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8083/api/v1/balance/weeks?today=$(date +%F)&page=0&size=20"

# A week with its seven days
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8083/api/v1/balance/weeks/2026-01-05?today=$(date +%F)"

# The last complete week with its result, and the target it gives
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8083/api/v1/balance/latest?today=$(date +%F)"
```
