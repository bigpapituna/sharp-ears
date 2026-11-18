# The basics road: 40 skill lessons in seven groups

> cook-shelves (after 2.33.0): the Skills tab no longer draws these groups as a road. They are open shelves, every lesson
> tappable, no numbers and no order (ui/cooking/Skills.kt), with a "Start here" shelf of five fundamentals
> (SkillShelves.START_HERE, gone once done; 2.34.0: without the pick, which shows right above it) and one "Try this next" pick (SkillShelves.tryNext: the first lesson not done in
> the group cooked from last, else Start here's). Group 1 is titled "Knife, heat and salt" now, not "First moves" (a stage).
> The order below is kept inside each shelf and in Recipes.BUNDLED.

This is a proposal for the wiring agent. Today the cooking course has one level, "Skills" (`COOK_SKILLS_ID` in
engine/cooking/CourseCooking.kt), and it holds all 16 existing skill lessons. cook-basics2 adds 24 more. With 40 lessons
the single level is too long to scan, so this splits it into seven levels. A learner works from knife and heat, through
water and eggs, to browning, then sauces, and finishes with the long pots.

Each group's line is written as a `CourseLevel` description, in the style of the current one.

## 1. First moves
*Knife, heat and salt: the three things every dish starts with.*

1. knife-cuts
2. garlic-ginger-herbs
3. pan-heat
4. season-to-taste
5. saute-sweat
6. caramelised-onions

## 2. Water and steam
*Boil, simmer, steam and poach: cooking with water.*

1. rice
2. pasta-water
3. blanch-steam
4. mashed-potatoes
5. poach
6. beans-lentils

## 3. Eggs, batter and dough
*Eggs in every state, then what flour and eggs make together.*

1. eggs-three-ways
2. boiled-eggs
3. omelette
4. pancake-batter
5. simple-dough

## 4. Browning and crisping
*Salt ahead, then high heat for a crust, crisp skin and colour.*

1. brine-marinate
2. searing
3. crisp-skin-fish
4. breaded-cutlet
5. stir-fry
6. roast-vegetables
7. roast-chicken

## 5. Pan and flour sauces
*Sauces built in the pan, or thickened with a roux.*

1. pan-sauce
2. roux-white-sauce
3. cheese-sauce
4. gravy
5. tomato-sauce
6. brown-butter

## 6. Whisked and blended sauces
*Emulsions, a custard and a green sauce: oil, yolks and patience.*

1. vinaigrette
2. mayonnaise
3. hollandaise
4. custard
5. pesto

## 7. Low and slow
*Stocks, soups, a curry base and a braise: the long pots.*

1. stock
2. broth
3. pureed-soup
4. curry-base
5. braise

## Why this order

- **Cross-references point backwards.** Each lesson that says "as in the ... lesson" comes after the lesson it names:
  - The garlic lesson and the sweating lesson both name the knife lesson.
  - Blanching and the cheese sauce name the pasta lesson.
  - The cheese sauce and the gravy name the white sauce.
  - The hollandaise names the mayonnaise.
  - The pureed soup names the sweating lesson.
  - The poach lesson names the broth.
  - Roast chicken names the stock.
  - The curry base names the dinner chickpea-spinach-curry.

  Two of these point forward, across groups: poach (group 2) names the broth (group 7), and roast chicken (group 4) names
  the stock (group 7). Both are asides about the leftovers: "keep the liquid", "keep the carcass". Neither lesson needs the
  other to work.
- **Gravy needs a roast.** It is made in the roasting pan, so it sits in the sauces group, after roast chicken in group 4.
- **The rules BasicsTest already checks still hold:**
  - season-to-taste comes right after pan-heat.
  - broth comes right after stock.
  - pasta-water comes right after rice.
  - roux-white-sauce comes after pan-sauce.

  `theRoadMeetsThemWhereALearnerWould` asserts that the skills total 16. It needs to become 40.
- **Each group starts with its easiest lesson and ends with its longest:**
  - Group 2 closes on beans-lentils, with its one-hour soak.
  - Group 4 closes on the whole bird.
  - Group 7 closes on the two-hour braise.
- **Eggs come before the egg sauces.** Group 3 covers eggs at every doneness before the yolk-thickened sauces in group 6,
  hollandaise and custard.

## Notes for the wiring

- The current level's description says "No shopping." That stays true for groups 1 and 2 and for most of group 3. Groups
  4 and 7 need meat or fish, so the line cannot go on every level.
- `Recipes.BUNDLED` lists skills in course order. The 40 ids above, in this order, can replace the 16 in the skills line.
- `Kitchen.SKILLS` (the skill chips on dinners) does not yet know any of the 24 new lessons. Good chip words:
  - stir-fry: "stir-fry", "wok"
  - braise: "braise"
  - poach: "poach"
  - crisp-skin-fish: "skin side down"
  - brine-marinate: "marinade", "marinate"
  - curry-base: "cumin seeds"
  - blanch-steam: "blanch"

  Check each word against the dinners before adding it.
- The coach rows are in scripts/basics2/<id>.coach.json, as `{"orig", "coach"}` with no key. When they are merged into
  coach_cooking.json, each row's key is `sha1(orig with whitespace collapsed)[:16]` (scripts/cooking_gap.py `key`).
