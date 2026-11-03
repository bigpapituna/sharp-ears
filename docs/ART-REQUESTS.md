# Art requests

One line per image: the file it will be read from, the pixel size, and the prompt to paste (docs/PACKS-PLAN.md "Art").
Nothing waits on these; the app ships with placeholders.

## Cooking (cook agent)

- `app/src/main/assets/art/subjects/cooking.webp`, 512x512: "A warm, friendly app tile: a cast-iron pan with two sunny-side-up eggs and a wooden spoon on a soft cream background, seen from above, flat painterly illustration, soft shadows, no text, square, centred, lots of breathing room at the edges."
- `app/src/main/assets/cooking/photos/eggs-three-ways.webp`, 1024x640: "Overhead food photo on a pale wooden board: three small plates side by side, soft scrambled eggs, a fried egg with lacy edges, a poached egg on toast with a runny yolk, a little salt and pepper, natural window light, shallow depth of field, no text, no hands, no logos."
- `app/src/main/assets/cooking/photos/garlic-tomato-spaghetti.webp`, 1024x640: "Overhead food photo: a shallow bowl of spaghetti in a glossy tomato and garlic sauce, torn basil leaves and grated parmesan on top, a fork resting on the rim, linen napkin, warm evening light, no text, no hands, no logos."
- For every other skill and dinner, one photo at `app/src/main/assets/cooking/photos/<recipe id>.webp`, 1024x640: "Overhead food photo of <the skill's result, e.g. 'an onion diced, sliced and minced in three neat piles next to a chef's knife'> on a pale wooden board, natural window light, shallow depth of field, no text, no hands, no logos."
