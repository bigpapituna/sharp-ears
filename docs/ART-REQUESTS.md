# Art requests (2.20 subject packs)

One line per image: the path the app will read it from, the pixel size, the prompt to paste (docs/PACKS-PLAN.md, "Art").
Nothing waits on these; the app ships flat colours and glyphs until they come.

## Strings (ukulele, guitar)

- `app/src/main/res/drawable-nodpi/fretboard_uke.webp`, 2048 x 512: Top-down photograph of a ukulele fretboard in warm walnut wood, seen flat and straight on, no frets, no strings, no inlay dots, no nut, soft even studio light, fine natural grain running left to right, seamless at the left and right edges, dark enough for white strings drawn over it, no text, no logo.
- `app/src/main/res/drawable-nodpi/fretboard_guitar.webp`, 2048 x 512: Top-down photograph of an acoustic guitar fretboard in dark rosewood, seen flat and straight on, no frets, no strings, no inlay dots, no nut, soft even studio light, fine grain running left to right, seamless at the left and right edges, dark enough for metal strings drawn over it, no text, no logo.
- `app/src/main/res/drawable-nodpi/subject_ukulele.webp`, 512 x 512: A soprano ukulele in light koa wood lying at a slight angle on a warm cream background, soft shadow, gentle morning light, simple and friendly, centred with room around it, no hands, no text, square.
- `app/src/main/res/drawable-nodpi/subject_guitar.webp`, 512 x 512: A steel-string acoustic guitar in natural spruce and mahogany lying at a slight angle on a warm cream background, soft shadow, gentle morning light, simple and friendly, centred with room around it, no hands, no text, square.
- `app/src/main/assets/art/strings/uke_hold.webp`, 1200 x 800: An adult's hands holding a ukulele to play, seen from the front, the left hand's third finger on the A string at the third fret (a C chord), the right thumb over the soundhole ready to strum, warm cream background, soft light, no face, no text.
- `app/src/main/assets/art/strings/guitar_hold.webp`, 1200 x 800: An adult's hands on an acoustic guitar seen from the front, the left hand's second and third fingers on the A and D strings at the second fret (E minor), the right hand with a pick over the soundhole, warm cream background, soft light, no face, no text.

## Chess (pk-chess)

The board draws Unicode glyph pieces until these exist (ui/chess/Board.kt, `// ponytail: glyphs`). Twelve pieces, one style, transparent backgrounds, each centred in its square with about 8% margin, lit from the top left, readable at 40 px on both light (#F0D9B5) and dark (#B58863) squares.

- app/src/main/res/drawable-nodpi/chess_wk.png, 256x256: "A single white chess king, flat vector illustration, soft rounded shapes, warm ivory body with a thin dark brown outline, subtle top-left highlight, centred, transparent background, no shadow on the ground, no text"
- app/src/main/res/drawable-nodpi/chess_wq.png, 256x256: "A single white chess queen, flat vector illustration, soft rounded shapes, warm ivory body with a thin dark brown outline, subtle top-left highlight, centred, transparent background, no shadow on the ground, no text"
- app/src/main/res/drawable-nodpi/chess_wr.png, 256x256: "A single white chess rook, flat vector illustration, soft rounded shapes, warm ivory body with a thin dark brown outline, subtle top-left highlight, centred, transparent background, no shadow on the ground, no text"
- app/src/main/res/drawable-nodpi/chess_wb.png, 256x256: "A single white chess bishop, flat vector illustration, soft rounded shapes, warm ivory body with a thin dark brown outline, subtle top-left highlight, centred, transparent background, no shadow on the ground, no text"
- app/src/main/res/drawable-nodpi/chess_wn.png, 256x256: "A single white chess knight facing left, flat vector illustration, soft rounded shapes, warm ivory body with a thin dark brown outline, subtle top-left highlight, centred, transparent background, no shadow on the ground, no text"
- app/src/main/res/drawable-nodpi/chess_wp.png, 256x256: "A single white chess pawn, flat vector illustration, soft rounded shapes, warm ivory body with a thin dark brown outline, subtle top-left highlight, centred, transparent background, no shadow on the ground, no text"
- app/src/main/res/drawable-nodpi/chess_bk.png, 256x256: "A single black chess king, flat vector illustration, soft rounded shapes, deep charcoal body with a thin cream outline, subtle top-left highlight, centred, transparent background, no shadow on the ground, no text"
- app/src/main/res/drawable-nodpi/chess_bq.png, 256x256: "A single black chess queen, flat vector illustration, soft rounded shapes, deep charcoal body with a thin cream outline, subtle top-left highlight, centred, transparent background, no shadow on the ground, no text"
- app/src/main/res/drawable-nodpi/chess_br.png, 256x256: "A single black chess rook, flat vector illustration, soft rounded shapes, deep charcoal body with a thin cream outline, subtle top-left highlight, centred, transparent background, no shadow on the ground, no text"
- app/src/main/res/drawable-nodpi/chess_bb.png, 256x256: "A single black chess bishop, flat vector illustration, soft rounded shapes, deep charcoal body with a thin cream outline, subtle top-left highlight, centred, transparent background, no shadow on the ground, no text"
- app/src/main/res/drawable-nodpi/chess_bn.png, 256x256: "A single black chess knight facing left, flat vector illustration, soft rounded shapes, deep charcoal body with a thin cream outline, subtle top-left highlight, centred, transparent background, no shadow on the ground, no text"
- app/src/main/res/drawable-nodpi/chess_bp.png, 256x256: "A single black chess pawn, flat vector illustration, soft rounded shapes, deep charcoal body with a thin cream outline, subtle top-left highlight, centred, transparent background, no shadow on the ground, no text"
- app/src/main/res/drawable-nodpi/subject_chess.png, 512x512: "The Sharp Ears pup, a small cheerful cartoon puppy, sitting behind a wooden chessboard and pushing a white knight forward with one paw, warm soft lighting, flat illustrated style matching a children's music app, cream background, no text"

## Cooking (cook agent)

- `app/src/main/assets/art/subjects/cooking.webp`, 512x512: "A warm, friendly app tile: a cast-iron pan with two sunny-side-up eggs and a wooden spoon on a soft cream background, seen from above, flat painterly illustration, soft shadows, no text, square, centred, lots of breathing room at the edges."
- `app/src/main/assets/cooking/photos/eggs-three-ways.webp`, 1024x640: "Overhead food photo on a pale wooden board: three small plates side by side, soft scrambled eggs, a fried egg with lacy edges, a poached egg on toast with a runny yolk, a little salt and pepper, natural window light, shallow depth of field, no text, no hands, no logos."
- `app/src/main/assets/cooking/photos/garlic-tomato-spaghetti.webp`, 1024x640: "Overhead food photo: a shallow bowl of spaghetti in a glossy tomato and garlic sauce, torn basil leaves and grated parmesan on top, a fork resting on the rim, linen napkin, warm evening light, no text, no hands, no logos."
- For every other skill and dinner, one photo at `app/src/main/assets/cooking/photos/<recipe id>.webp`, 1024x640: "Overhead food photo of <the skill's result, e.g. 'an onion diced, sliced and minced in three neat piles next to a chef's knife'> on a pale wooden board, natural window light, shallow depth of field, no text, no hands, no logos."

## Delivered (2026-11-02, Roy's Gemini set, 21 WebP files in res/drawable-nodpi)

- `tile_{piano,ukulele,guitar,chess,cooking}.webp`, 512x512: the subject tiles. Shown in Today's subject chips and in Learn's
  header for a subject other than piano. They satisfy the strings section's `subject_ukulele` / `subject_guitar`, the chess
  section's `subject_chess` and the cooking section's `art/subjects/cooking.webp` requests (the file names differ).
- `skill_{knife,pan_heat,eggs,pan_sauce,stock,vinaigrette,rice,searing}.webp` and
  `dinner_{spaghetti,shakshuka,frittata,salmon,risotto,steak,lemon_chicken,bolognese}.webp`, 800x600: one per recipe, mapped to its
  id in ui/cooking/PantryPicker.kt `recipeArt`. Shown on the recipe's lesson card, the pantry picker's rows and the cooking session's
  header. They satisfy the cooking section's `cooking/photos/<recipe id>.webp` requests.
- Still open: the fretboard woods and the hands holding the instruments (strings), the twelve chess pieces (the board keeps its
  glyphs, as Roy chose).

## cook-basics: the eight new skills (no art yet; they borrow the closest existing photo)

Covers: `app/src/main/res/drawable-nodpi/skill_<id with underscores>.webp`, 800x600, then point ui/cooking/PantryPicker.kt `recipeArt`
at them (today it borrows skill_vinaigrette, skill_stock, skill_pan_sauce, dinner_shakshuka, technique_dice, technique_sear_crust,
dinner_spaghetti and technique_emulsion). Step photos: host files `cooking/steps/step-<id>-<n>.webp`, 4:3, then
art/steps/steps-map.json and scripts/steps-map-basics.json (the borrowed ones now), rerun scripts/step_photos.py.
- season-to-taste (`skill_season_to_taste`): a steaming mug of stock on a wooden board with a lemon half, a salt pinch bowl, a pepper mill and two tasting spoons. Steps 4 (lemon drops into the pot), 5 (a thread of olive oil), 8 (two spoons side by side, plain and seasoned).
- broth (`skill_broth`): a clear golden chicken broth in a mug, a chicken thigh and carrots blurred behind. Steps 0 (chicken thighs in the pot, not bones), 7 (a thermometer in the thickest part), 9 (a spoon of broth being tasted).
- roux-white-sauce (`skill_roux_white_sauce`): a small pot of smooth ivory sauce, a whisk resting in it, a pinch of nutmeg beside. Steps 2 (flour whisked into melted butter), 3 (the pale roux bubbling), 8 (sauce coating a tilted spoon).
- tomato-sauce (`skill_tomato_sauce`): a wide pan of thick red sauce with torn basil, a jar beside it. Steps 1 (crushing whole tomatoes by hand in a bowl), 6 (the simmering sauce with oil at its edges).
- caramelised-onions (`skill_caramelised_onions`): a wide pan of deep brown, jammy onions and a wooden spoon. Steps 4, 5 and 7 (the three colours: glassy and pale, golden, deep brown), 1 (even half moons on a board).
- roast-vegetables (`skill_roast_vegetables`): a heavy tray of golden-edged roasted carrots and cauliflower with a lemon half. Steps 4 (a single layer with gaps on the hot tray), 6 (undersides browned, a spatula lifting one), 7 (a fork sliding into a piece).
- pasta-water (`skill_pasta_water`): glossy spaghetti in a wide pan, a mug of cloudy pasta water beside it. Steps 2 (salt going into the boiling pot), 7 (the mug of cloudy water and tongs lifting the pasta), 8 (tossing the pasta into a glossy sauce).
- mayonnaise (`skill_mayonnaise`): a bowl of pale mayonnaise and a small bowl of aioli, a lemon half and a garlic clove. Steps 0 (a pasteurised egg carton and an egg), 3 (oil dripping into the yolk while whisking), 4 (the thick stream), 10 (a split sauce and the rescue).
