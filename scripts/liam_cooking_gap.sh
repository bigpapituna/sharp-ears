#!/bin/bash
# 2.27.2: Liam's cooking lines still missing (scripts/liam_cooking_gap.json, written by scripts/cooking_gap.py): the "how long"
# and timer lines, the library's chat, ask and what-you-need lines, a Trending week's steps. Own folder so line indices never touch
# subjects/ or recipes_b*/. Same settings as recipes/liam_recipes_b4.sh (liam_lowfix.sh's). Uses the GPU: run only while the LTX
# video render is stopped. Nothing is copied into the app here: after it, copy app_opus/*.ogg into
# app/src/afterdark/assets/coach/male_us/course and re-run scripts/cooking_gap.py (CLAUDE.md "2.27.2").
cd /c/dev/tools/tts-bakeoff/voices; CB=../venv-cb/Scripts/python.exe; S=/d/tts-voices/subjects_status; D=/d/tts-voices/liam/cooking_gap; mkdir -p $D
export COACH_JSON='C:\dev\piano-wt\cook-video\scripts\liam_cooking_gap.json' COURSE_DIR=cooking_gap TAKES=3 VOICE=liam LOWFIX=1; unset LIMIT
echo "cooking_gap_liam_begin 0 $(date '+%a %F %T')" >> $S
$CB course_render.py > $D/render.out 2>&1; echo "cooking_gap_render_liam $? $(date '+%a %F %T')" >> $S
python course_asr.py > $D/asr.out 2>&1; echo "cooking_gap_asr_liam $? $(date '+%a %F %T')" >> $S
$CB course_post.py > $D/post.out 2>&1; echo "cooking_gap_post_liam $? $(date '+%a %F %T')" >> $S
