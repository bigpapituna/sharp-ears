# The basics road, part 3: 30 more skill lessons in five groups

Wired as proposed on branch cook-basics3 (CLAUDE.md "cook-basics3 wiring"): the five groups are shelves 8 to 12 of the
Skills tab, in this order. It was a proposal for the wiring agent. cook-basics3 adds 30 skill lessons to the 40 on the basics road
(`docs/basics-road.md`). The first batch taught the grammar: knife, heat, eggs, a roux, a stock. This batch teaches the
vocabulary the recipe library actually uses: the French mother sauces and their children, a full shelf of stocks, the
sauces and spice work of the other cuisines in the library, and a handful of pantry skills (rice, dough, pickles, a
fryer, a meringue).

Every lesson has 8 to 12 steps, a talk file (`assets/cooking/talk/<id>.json`), a coach file
(`scripts/basics3/<id>.coach.json`) and photo briefs (`scripts/basics3/photos.json`, keys `<id>__step-<i>` and
`<id>__cover`). The content is generated from `scripts/basics3/src/*.py` by `scripts/basics3/gen.py`, and checked by
`scripts/basics3/check.py`, `scripts/basics3/photo_lint.py` and `recipes/validate_talk.py`.

Each group's line is written as a `CourseLevel` description. Under each lesson: why it matters, and the library recipes
it helps with.

## 8. French sauces
*Butter, cream, wine and stock: the sauces a restaurant kitchen is built on.*

1. **veloute**: a blond roux with white stock, the base for half the sauces below. Helps: chicken-noodle-soup, mushroom-stroganoff, stovetop-mac-cheese.
2. **brown-sauce**: browned vegetables, a brown roux and a long simmer, a home espagnole that reduces to demi-glace. Helps: beef-stew, cottage-pie, chili-con-carne.
3. **red-wine-reduction**: the quick sauce for any roast or chop, reduced and mounted with butter. Helps: lamb-chops-mint-yogurt, beef-stew, sausage-peppers-sheet-pan.
4. **mushroom-cream-sauce**: browning mushrooms dry, then wine and cream. Helps: mushroom-stroganoff, garlic-butter-mushrooms, creamy-tomato-rigatoni.
5. **peppercorn-sauce**: a pan sauce with toasted pepper, brandy, stock and cream. Helps: pork-chops-mustard-sauce, chicken-piccata, lamb-chops-mint-yogurt.
6. **beurre-blanc**: an emulsion of cold butter in a wine reduction, the lesson in temperature. Helps: fish-brown-butter-capers, chicken-piccata, mussels-white-wine.
7. **bearnaise**: hollandaise with a tarragon reduction. It goes last because it builds on the hollandaise lesson. Helps: avocado-toast-poached-egg, roasted-broccoli-parmesan, egg-cheese-breakfast-sandwich.

## 9. Stocks
*Vegetable, fish, dashi and brown beef: the liquids that sit under everything.*

1. **vegetable-stock**: browned vegetables, no salt, 45 minutes. Helps: minestrone, red-lentil-dal, sweet-potato-black-bean-chili, herby-couscous-salad.
2. **fish-stock**: 20 minutes, never longer. Helps: mussels-white-wine, lemon-shrimp-orzo, garlic-shrimp-linguine.
3. **dashi**: kombu and bonito, never boiled. Helps: miso-salmon-greens, korean-beef-rice-bowls.
4. **brown-beef-stock**: roasted bones and a five-hour simmer, the longest pot in this batch. Helps: beef-stew, cottage-pie, chili-con-carne, minestrone.

## 10. Sauces and spice from around the table
*Herbs, yogurt, tahini, peanut, soy and lime: the sauces of the other cuisines in the library.*

1. **fresh-salsa**: the easiest sauce, and the lesson in salting and draining. Helps: fresh-tomato-salsa, huevos-rancheros, beef-tacos, black-bean-burrito-bowls, breakfast-burrito, tomato-bruschetta.
2. **chimichurri**: a raw herb sauce, chopped by knife. Helps: sausage-peppers-sheet-pan, halloumi-veg-traybake, beef-tacos.
3. **yogurt-sauce**: tzatziki and raita, with the squeeze that keeps them thick. Helps: tzatziki-pita-chips, greek-chicken-bowls, lamb-chops-mint-yogurt, red-lentil-dal.
4. **tahini-sauce**: the seize-then-loosen trick. Helps: roasted-cauliflower-tahini, classic-hummus, greek-chicken-bowls.
5. **peanut-satay-sauce**: a pantry sauce for noodles, skewers and tofu. Helps: peanut-noodles, crispy-tofu-stir-fry, chicken-broccoli-stir-fry.
6. **teriyaki-glaze**: soy, mirin and sugar reduced, brushed on late. Helps: honey-garlic-chicken-rice, miso-salmon-greens, korean-beef-rice-bowls, beef-broccoli-stir-fry.
7. **nuoc-cham**: sweet, sour, salty and hot in balance, and the lesson in tasting. Helps: fish-tacos-slaw, spicy-salmon-rice-bowls, creamy-coleslaw.
8. **toast-grind-spices**: whole spices, dry heat, a mortar. Helps: chili-con-carne, beef-tacos, chicken-fajitas-sheet-pan, butter-chicken, sweet-potato-black-bean-chili.
9. **tadka**: spices in hot oil, poured on at the end. It comes after the spice lesson. Helps: red-lentil-dal, butter-chicken.

## 11. Rice, dough and the fryer
*Rice for the bowls, flatbread and pasta from flour, pickles, and hot oil used safely.*

1. **sushi-rice**: rinsing, steaming and seasoning short-grain rice. Helps: spicy-salmon-rice-bowls, korean-beef-rice-bowls, miso-salmon-greens.
2. **quick-pickles**: a brine and an hour. Helps: beef-tacos, fish-tacos-slaw, smash-burgers, korean-beef-rice-bowls, black-bean-burrito-bowls.
3. **flatbread**: yogurt dough in a dry pan, no yeast and no rise. Helps: tzatziki-pita-chips, greek-chicken-bowls, cheese-quesadillas, butter-chicken.
4. **fresh-pasta**: flour, eggs and a rolling pin. It follows the pasta-water lesson. Helps: cacio-e-pepe, spaghetti-carbonara, garlic-shrimp-linguine, pesto-pasta-green-beans.
5. **deep-frying**: oil depth, temperature and what to do if it catches fire. Helps: fish-tacos-slaw, chicken-parmesan.

## 12. Butter, sugar and meat
*Shaping and mixing: the butter and sugar behind baking, the chocolate and egg whites of dessert, and ground meat.*

1. **compound-butter**: butter as a sauce you slice. Helps: garlic-bread, garlic-butter-mushrooms, skillet-street-corn, crispy-chicken-thighs.
2. **creaming-butter-sugar**: the air behind every cookie and loaf. Helps: chocolate-chip-cookies, banana-bread, lemon-drizzle-loaf, fudgy-brownies.
3. **meringue**: egg whites to stiff peaks. Helps: eton-mess.
4. **melting-chocolate**: a gentle melt, a seize rescue and a ganache. Helps: chocolate-dipped-strawberries, chocolate-mousse, molten-chocolate-cakes, fudgy-brownies.
5. **ground-meat-shaping**: a panade, a light hand and a test fry. Helps: meatballs-tomato-sauce, smash-burgers, beef-tacos, stuffed-peppers.

## Why this order

- **Cross-references point backwards.** Veloute (group 8) comes after roux-white-sauce on the first road. Bearnaise
  is hollandaise with a reduction, so it follows the hollandaise lesson on the first road. The tadka lesson follows the
  spice lesson, and fresh-pasta follows the pasta-water lesson, which covers the cooking water.
- **Each group starts with its easiest lesson and ends with its longest or fussiest.** Group 8 ends on bearnaise, group 9
  on the five-hour beef stock, group 10 on the tadka's thirty seconds of fast work, group 11 on the fryer.
- **The skills with a fire or raw-egg risk say so in the first step.** Bearnaise opens with the raw-egg warning, and
  deep-frying puts the lid and the no-water rule before the oil is hot.

## Notes for the wiring

- The 30 ids above, in this order, go after the 40 on the first road in `Recipes.BUNDLED`. Together the course has 70
  skills. `theRoadMeetsThemWhereALearnerWould` asserts a skill total and will need the new number.
- No lesson uses a field that the 40 existing ones do not. Each has `id`, `title`, `serves` (0), `minutes`,
  `ingredients`, `skill` (true) and `steps` with `text`, `seconds`, `timer`, `checkIn`, and where present `chat` and `ask`.
- Good skill-chip words for `Kitchen.SKILLS`, to check against the dinners first: "mortar", "toast the spices" and
  "cumin seeds" (toast-grind-spices, tadka), "pickle" (quick-pickles), "tahini" (tahini-sauce), "meatball" and "patties"
  (ground-meat-shaping), "cream the butter" (creaming-butter-sugar), "meringue" (meringue).
- The coach rows are in `scripts/basics3/<id>.coach.json`, as `{"orig", "coach"}` with no key. When merged into
  `coach_cooking.json`, each row's key is `sha1(orig with whitespace collapsed)[:16]` (`scripts/cooking_gap.py` `key`).
- The photo briefs are in `scripts/basics3/photos.json`. They leave out style, lighting and setting, which are added later.
