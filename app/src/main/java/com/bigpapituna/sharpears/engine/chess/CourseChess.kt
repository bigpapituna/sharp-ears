package com.bigpapituna.sharpears.engine.chess

import com.bigpapituna.sharpears.engine.CourseLesson
import com.bigpapituna.sharpears.engine.CourseLevel
import com.bigpapituna.sharpears.engine.Step
import com.bigpapituna.sharpears.engine.StepKind
import com.bigpapituna.sharpears.engine.playground.Game
import com.bigpapituna.sharpears.engine.scene
import com.bigpapituna.sharpears.engine.theory.BoardStep
import com.bigpapituna.sharpears.engine.theory.BoardVisual
import com.bigpapituna.sharpears.engine.theory.Mood
import com.bigpapituna.sharpears.engine.theory.Scene

/**
 * The chess course (packs 2.20.0, docs/PACKS-PLAN.md): 20 short lessons in four levels. Explainers are READ steps (a caption
 * a scene); the doing is a PLAY step that carries a [Game] and no exercise: [Game.ChessReach] ("move the knight to every
 * square it can reach") and [Game.ChessPuzzle] (a theme and a rating band from assets/chess/puzzles.json). The themes are
 * Lichess's names: mateIn1, mateIn2, fork, pin, skewer, discoveredAttack, backRankMate, hangingPiece, opening, endgame.
 * Squares are written as the board names them (d4); the voice reads the text as it stands.
 * The positions in the explainers were checked with a move generator (python-chess), not by eye.
 * packs-visuals: every explainer scene plays its example on a mini board ([pos], below).
 */
private fun lesson(id: String, title: String, summary: String, vararg steps: Step) = CourseLesson("chess-$id", title, summary, steps.toList())

private fun read(vararg scenes: Scene) = Step(StepKind.READ, scenes.joinToString(" ") { it.caption }, scenes = scenes.toList())

private fun reach(text: String, piece: String, from: String) = Step(StepKind.PLAY, text, null, game = Game.ChessReach(piece = piece, from = from))

// 2.22.1 (QA-2.21 C-04): a puzzle belongs to one theme (Puzzles.lessonOf); steps of a theme take bands that do not meet
// (`400 until 800`, then `800..1200`), and the five mate-in-one steps (castling, check, mate-1, mate-1b twice) split the mates by
// rating, so no puzzle is in two steps' bands.
private fun puzzles(text: String, theme: String, rating: IntRange, count: Int) =
    Step(StepKind.PLAY, text, null, game = Game.ChessPuzzle(theme = theme, rating = rating, count = count))

private const val SLIP = "One slip a puzzle is fine."

// packs-visuals: each scene plays its example on a mini board (engine/theory BoardVisual). [pos] takes a FEN, White to move
// unless it says otherwise; [mv] plays a move (UCI) with its arrows and tinted squares, [show] only marks. SubjectVisualsTest
// checks every FEN and move with chesslib, and the mates and the stalemate the captions promise.
private const val START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
private fun pos(fen: String, vararg steps: BoardStep, ms: Int = 1500) = BoardVisual(if (' ' in fen) fen else "$fen w - - 0 1", steps.toList(), ms)
private fun words(s: String) = s.split(' ').filter { it.isNotBlank() }
private fun mv(uci: String, arrows: String = "", tint: String = "") = BoardStep(uci, words(arrows), words(tint))
private fun show(arrows: String = "", tint: String = "") = BoardStep(null, words(arrows), words(tint))

val COURSE_CHESS: List<CourseLevel> = listOf(
    CourseLevel("chess-pieces", "The board and the pieces", "The squares, the six pieces and how each one moves.", listOf(
        lesson("board", "The board and its squares", "Eight files, eight ranks, and a name for every square.",
            read(
                scene("A chess board has 64 squares, eight rows of eight, light and dark taking turns.", pos("8/8/8/8/8/8/8/8", show(tint = "a1 b1 c1 d1 e1 f1 g1 h1"), show(tint = "a1 a2 a3 a4 a5 a6 a7 a8")), Mood.EXPLAIN),
                scene("The columns are called files. They are named a to h, from left to right as White sees the board.", pos("8/8/8/8/8/8/8/8", show(tint = "a1 a2 a3 a4 a5 a6 a7 a8"), show("a1h1", "h1 h2 h3 h4 h5 h6 h7 h8")), Mood.POINT),
                scene("The rows are called ranks. They are numbered 1 to 8, starting on White's side.", pos("8/8/8/8/8/8/8/8", show(tint = "a1 b1 c1 d1 e1 f1 g1 h1"), show("a1a8", "a8 b8 c8 d8 e8 f8 g8 h8")), Mood.EXPLAIN),
                scene("A square is named by its file, then its rank. The corner on White's left is a1, and the one beside it is b1.", pos("8/8/8/8/8/8/8/8", show(tint = "a1"), show(tint = "b1")), Mood.POINT),
                scene("Set the board so there is a light square in each player's right-hand corner.", pos(START, show(tint = "h1"), show(tint = "h1 a8")), Mood.EXPLAIN),
                scene("White takes the bottom two ranks and Black the top two. On the back rank the rooks go in the corners, then knights, then bishops.", pos("rnb2bnr/8/8/8/8/8/8/RNB2BNR", show(tint = "a1 b1 c1 d1 e1 f1 g1 h1 a2 b2 c2 d2 e2 f2 g2 h2 a7 b7 c7 d7 e7 f7 g7 h7 a8 b8 c8 d8 e8 f8 g8 h8"), show(tint = "a1 h1 a8 h8"), show(tint = "b1 g1 b8 g8"), show(tint = "c1 f1 c8 f8")), Mood.EXPLAIN),
                scene("The queen goes on the square of her own colour, so the white queen starts on d1, a light square. The king goes beside her on e1.", pos("rnbqkbnr/8/8/8/8/8/8/RNBQKBNR", show(tint = "d1 d8"), show(tint = "e1 e8")), Mood.EXPLAIN)),
            read(
                scene("The pawns fill the second rank for White and the seventh for Black.", pos(START, show(tint = "a2 b2 c2 d2 e2 f2 g2 h2"), show(tint = "a7 b7 c7 d7 e7 f7 g7 h7")), Mood.EXPLAIN),
                scene("White always moves first, and then you take turns, one move each. You can never pass.", pos(START, mv("e2e4"), mv("e7e5"), mv("g1f3")), Mood.POINT)),
            reach("A first walk around the board. The rook starts on a1. Move it to every square it can reach, and say each square's name as you go.", "R", "a1")),

        lesson("king", "The king", "One step in any direction, and never into danger.",
            read(
                scene("The king is the piece the whole game is about. Lose him to checkmate and the game is over.", pos(START, show(tint = "e1"), show(tint = "e1 e8")), Mood.POINT),
                scene("He moves one square in any direction: forwards, backwards, sideways or diagonally.", pos("8/8/8/8/3K4/8/8/8", show("d4d5 d4e5 d4e4 d4e3 d4d3 d4c3 d4c4 d4c5", "c3 d3 e3 c4 e4 c5 d5 e5")), Mood.EXPLAIN),
                scene("He captures by moving onto an enemy piece, just as the others do.", pos("7k/8/8/4p3/3K4/8/8/8", show("d4e5", "e5"), mv("d4e5")), Mood.EXPLAIN),
                scene("But the king can never move onto a square the enemy attacks. For that reason, two kings can never stand side by side.", pos("8/8/8/8/3K1k2/8/8/8", show(tint = "e3 e4 e5")), Mood.POINT),
                scene("The king is slow and precious. Early in the game you will tuck him away behind his pawns.", pos("rnbqk2r/pppp1ppp/5n2/2b1p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4", mv("e1g1"), show(tint = "g1 f2 g2 h2")), Mood.EXPLAIN)),
            reach("The king starts on d4, in the middle. Move him to every square he can reach.", "K", "d4"),
            reach("Now the king in a corner, on a1. How many squares does he have?", "K", "a1")),

        lesson("queen", "The queen", "Any distance in a straight line, the strongest piece on the board.",
            read(
                scene("The queen is the strongest piece. She is worth about nine pawns.", pos("8/8/8/8/3Q4/8/8/8", show(tint = "d4"), show("d4d8 d4d1 d4a4 d4h4 d4a7 d4h8 d4a1 d4g1")), Mood.POINT),
                scene("She slides any number of squares along a file, along a rank or along a diagonal.", pos("8/8/8/8/3Q4/8/8/8", show("d4d8 d4d1"), show("d4a4 d4h4"), show("d4a7 d4h8 d4a1 d4g1")), Mood.EXPLAIN),
                scene("She can never jump over a piece. If one of her own is in the way she stops short, and if an enemy is in the way she can capture it and stop there.", pos("k7/3p4/8/8/3Q1P2/8/8/K7", show("d4e4", "f4"), show("d4d7", "d7"), mv("d4d7")), Mood.EXPLAIN),
                scene("A good way to remember it: the queen moves like a rook and a bishop put together.", pos("8/8/8/8/3Q4/8/8/8", show("d4d8 d4d1 d4a4 d4h4"), show("d4a7 d4h8 d4a1 d4g1"), show("d4d8 d4d1 d4a4 d4h4 d4a7 d4h8 d4a1 d4g1")), Mood.EXPLAIN)),
            reach("The queen starts on d4. Move her to every square she can reach.", "Q", "d4")),

        lesson("rook", "The rook", "Along the files and ranks, as far as the road is clear.",
            read(
                scene("The rook slides any number of squares in a straight line, along a file or a rank, never on a diagonal.", pos("8/8/8/8/3R4/8/8/8", show("d4d8 d4d1"), show("d4a4 d4h4")), Mood.POINT),
                scene("Like the queen, he cannot jump. He stops before his own pieces and may capture the first enemy piece in his way.", pos("k7/8/3p4/8/3R2P1/8/8/K7", show("d4f4", "g4"), show("d4d6", "d6"), mv("d4d6")), Mood.EXPLAIN),
                scene("A rook is worth about five pawns. He is strongest on an open file, a file with no pawns on it.", pos("6k1/ppp2ppp/8/8/8/8/PPP2PPP/3R2K1", show(tint = "d1 d2 d3 d4 d5 d6 d7 d8"), show("d1d7")), Mood.EXPLAIN)),
            reach("The rook starts on d4. Move him to every square he can reach.", "R", "d4"),
            reach("Now the rook on h1, in the corner.", "R", "h1")),

        lesson("bishop", "The bishop", "Along the diagonals, always on the same colour.",
            read(
                scene("The bishop slides any number of squares along a diagonal. He cannot jump over pieces.", pos("8/8/8/8/3B4/8/8/8", show("d4a7 d4h8"), show("d4a1 d4g1")), Mood.POINT),
                scene("A bishop stays on one colour of square for the whole game. One of your bishops runs on light squares and the other on dark ones.", pos("8/8/8/8/8/8/8/2B2B2", show("c1a3 c1h6", "c1"), show("f1a6 f1h3", "f1")), Mood.EXPLAIN),
                scene("A bishop is worth about three pawns. Two bishops together cover every square on the board between them.", pos("8/8/8/8/8/8/8/2B2B2", show("c1a3 c1h6 f1a6 f1h3", "c1 f1")), Mood.EXPLAIN)),
            reach("The bishop starts on d4. Move him to every square he can reach.", "B", "d4"),
            reach("Now a bishop on c1, where it starts the game.", "B", "c1")),

        lesson("knight", "The knight", "The L-shaped jump, and the only piece that leaps.",
            read(
                scene("The knight moves in an L: two squares in a straight line, then one square to the side.", pos("8/8/8/8/3N4/8/8/8", show("d4d6"), show("d4d6 d6e6", "e6"), show(tint = "c2 e2 b3 f3 b5 f5 c6 e6")), Mood.POINT),
                scene("He is the only piece that jumps. Other pieces, yours or the enemy's, are no obstacle.", pos(START, mv("g1f3"), mv("b8c6"), mv("b1c3")), Mood.EXPLAIN),
                scene("A knight always lands on the opposite colour from the one he left.", pos("8/8/8/8/3N4/8/8/8", show(tint = "d4"), show(tint = "c2 e2 b3 f3 b5 f5 c6 e6")), Mood.EXPLAIN),
                scene("A knight is worth about three pawns. In the middle of the board he reaches eight squares, but in a corner only two, so bring him to the centre.", pos("8/8/8/8/3N4/8/8/N7", show(tint = "c2 e2 b3 f3 b5 f5 c6 e6"), show(tint = "b3 c2")), Mood.EXPLAIN)),
            reach("The knight starts on d4. Move him to every square he can reach.", "N", "d4"),
            reach("Now the knight in the corner, on a1.", "N", "a1")),

        lesson("pawn", "The pawn", "Forward one step, capture on the diagonal, and a crown at the far end.",
            read(
                scene("A pawn moves straight forward, one square at a time, and never backwards.", pos("7k/8/8/8/8/8/4P3/K7", mv("e2e3"), mv("h8g8"), mv("e3e4")), Mood.POINT),
                scene("From its starting square, a pawn may move two squares forward instead of one, if both squares are empty.", pos("7k/8/8/8/8/8/4P3/K7", show("e2e3 e2e4", "e3 e4"), mv("e2e4")), Mood.EXPLAIN),
                scene("A pawn captures differently from how it moves. It takes one square diagonally forward, never straight ahead.", pos("7k/8/8/3ppp2/4P3/8/8/K7", show(tint = "e5"), show("e4d5 e4f5"), mv("e4d5")), Mood.EXPLAIN),
                scene("When a pawn reaches the far rank it promotes. You swap it for a queen, a rook, a bishop or a knight, and almost always you choose the queen.", pos("8/4P3/7k/8/8/8/8/K7", show("e7e8", "e8"), mv("e7e8q")), Mood.EXPLAIN),
                scene("That is why a pawn is worth only one point, yet a pawn close to the far rank can be worth a great deal more.", pos("8/4P3/7k/8/8/8/P7/K7", show(tint = "a2"), show("e7e8", "e7")), Mood.CHEER)),
            reach("The pawn starts on e2. Move it to every square it can reach.", "P", "e2")),

        lesson("castling", "Castling and en passant", "Two special moves: the king's shelter, and the pawn that is taken in passing.",
            read(
                scene("Castling is the one move where two pieces move at once. The king steps two squares towards a rook, and the rook jumps to the other side of him.", pos("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1", show("e1g1 h1f1"), mv("e1g1")), Mood.POINT),
                scene("On the short side, the king goes from e1 to g1 and the rook from h1 to f1. On the long side, the king goes to c1 and the rook from a1 to d1.", pos("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1", show("e1g1 h1f1", "g1 f1"), show("e1c1 a1d1", "c1 d1"), mv("e1g1")), Mood.EXPLAIN),
                scene("You can castle only if neither the king nor that rook has moved before, and there is nothing between them.", pos("r3k2r/8/8/8/8/8/8/R3K1NR w KQkq - 0 1", show("e1g1", "f1 g1"), show(tint = "g1")), Mood.EXPLAIN),
                scene("You cannot castle out of check, through a square the enemy attacks, or into check.", pos("4kr2/8/8/8/8/8/8/R3K2R w KQ - 0 1", show("f8f1", "f1 g1"), show("e1c1 a1d1"), mv("e1c1")), Mood.EXPLAIN),
                scene("It is worth the trouble. The king reaches safety and the rook comes into the game, in one move.", pos("4k3/pppppppp/8/8/8/8/5PPP/4K2R w K - 0 1", mv("e1g1"), show(tint = "g1 f2 g2 h2")), Mood.EXPLAIN),
                scene("The other special move is en passant, which is French for in passing.", pos("4k3/3p4/8/4P3/8/8/8/4K3 b - - 0 1", mv("d7d5"), mv("e5d6")), Mood.EXPLAIN),
                scene("Say your pawn stands on the fifth rank, and an enemy pawn on the next file jumps two squares to land beside you. You may capture it as if it had moved just one square.", pos("4k3/3p4/8/4P3/8/8/8/4K3 b - - 0 1", show(tint = "e5"), mv("d7d5", "d7d5"), show("e5d6", "d5"), mv("e5d6")), Mood.POINT),
                scene("You must do it right away. If you wait a move, the chance is gone.", pos("4k3/3p4/8/4P3/8/8/8/4K3 b - - 0 1", mv("d7d5"), show("e5d6", "d6"), mv("e5d6")), Mood.EXPLAIN)),
            puzzles("A warm-up with all the pieces. Three checkmates in one move. $SLIP", "mateIn1", 400 until 520, 3))
    )),

    CourseLevel("chess-mating", "Check and mate", "Giving check, escaping it, and ending the game.", listOf(
        lesson("check", "Check", "When the king is attacked, you must answer at once.",
            read(
                scene("A king that is attacked is in check. A player in check must get out of it on that very move.", pos("4k3/8/8/8/8/8/8/R3K3", mv("a1a8"), show("a8e8", "e8")), Mood.POINT),
                scene("There are three ways out. Move the king to a safe square, put a piece in the way, or capture the piece that gives check.", pos("R3k3/8/1n6/8/8/8/8/4K3 b - - 0 1", show("a8e8", "e8"), show("e8e7", "e7"), show("b6c8", "c8"), show("b6a8", "a8"), mv("b6a8")), Mood.EXPLAIN),
                scene("You cannot block a check from a knight, because it jumps. Against a knight, you move the king or take the knight.", pos("4k3/8/3N4/8/8/8/8/4K3 b - - 0 1", show("d6e8", "e8"), mv("e8f8")), Mood.EXPLAIN),
                scene("If two pieces give check at once, it is a double check. Only a king move helps then.", pos("4k3/8/8/8/4B3/8/8/4R1K1", mv("e4c6"), show("c6e8 e1e8", "e8"), mv("e8f7")), Mood.EXPLAIN),
                scene("You may never make a move that leaves your own king in check, or puts him there.", pos("4k3/4r3/8/8/8/8/4B3/4K3", show(tint = "e2"), show("e7e1", "e2")), Mood.POINT)),
            puzzles("These three all end in a check that has no answer. Find the move. $SLIP", "mateIn1", 520 until 600, 3)),

        lesson("mate-1", "Checkmate in one", "Check, with no way out.",
            read(
                scene("Checkmate is a check the player cannot answer. The game is over, and the player who gave it wins.", pos("6k1/5ppp/8/8/8/8/8/4R1K1", mv("e1e8"), show(tint = "g8")), Mood.POINT),
                scene("To see if it is mate, ask three questions. Can the king move to a safe square? Can the checking piece be captured? Can anything block the check?", pos("4R1k1/5ppp/8/8/8/8/8/6K1 b - - 1 1", show(tint = "f8 h8"), show(tint = "e8"), show(tint = "f8")), Mood.THINK),
                scene("If every answer is no, it is checkmate.", pos("4R1k1/5ppp/8/8/8/8/8/6K1 b - - 1 1", show("e8g8", "g8")), Mood.EXPLAIN),
                scene("A common pattern: a queen next to the king, with a second piece protecting her. The king cannot take the queen, so he has nowhere to go.", pos("7k/Q7/6K1/8/8/8/8/8", mv("a7g7"), show(tint = "g6")), Mood.EXPLAIN),
                scene("Another: two rooks on neighbouring ranks push the king to the edge, one rank at a time, until one gives mate on the last rank.", pos("8/8/8/8/4k3/8/R7/1R4K1", mv("b1b4"), mv("e4e5"), mv("a2a5"), mv("e5e6"), mv("b4b6"), mv("e6e7"), mv("a5a7"), mv("e7e8"), mv("b6b8"), ms = 900), Mood.EXPLAIN)),
            puzzles("Five checkmates in one move. Look at every check you could give. $SLIP", "mateIn1", 600 until 800, 5)),

        lesson("mate-1b", "Harder mates in one", "The checks that are easy to miss.",
            read(
                scene("The key to a mate in one is to list every check you can give, with every piece, and test each one with the three questions.", pos("6k1/5ppp/8/8/8/8/1Q6/4R1K1", show("b2b8"), show("b2g7"), show("e1e8"), mv("e1e8")), Mood.THINK),
                scene("There are rarely more than a handful of checks, so it takes only a few seconds.", pos("6k1/5ppp/8/8/8/8/1Q6/4R1K1", show("b2b8 b2g7 e1e8")), Mood.EXPLAIN),
                scene("Look for the smothered mate. Say the black king is on h8, a rook on g8 and pawns on g7 and h7. A white knight landing on f7 gives check, and his own pieces block every square.", pos("6rk/6pp/8/6N1/8/8/8/6K1", show(tint = "g8 g7 h7"), mv("g5f7")), Mood.POINT),
                scene("Look for the queen with support. Say the black king is on h8 and a white bishop on b2 watches the long diagonal. A white queen landing on g7 is protected by the bishop, and it is mate.", pos("7k/6p1/8/8/8/8/1B6/6QK", show("b2g7", "g7"), mv("g1g7", "b2g7")), Mood.EXPLAIN),
                scene("And watch for checks made by a piece uncovering another one. That comes up again soon.", pos("4k3/8/8/8/4N3/8/8/4R1K1", show(tint = "e4"), mv("e4c5", "e1e8")), Mood.EXPLAIN)),
            puzzles("Five more mates in one, a little harder. $SLIP", "mateIn1", 800 until 900, 5),
            puzzles("One more set of five. Take your time over each one. $SLIP", "mateIn1", 900..1100, 5)),

        lesson("mate-2", "Checkmate in two", "One forcing move, then mate whatever they do.",
            read(
                scene("In a mate in two, you move, your opponent makes any reply, and you give checkmate. It has to work against every reply they have.", pos("4k3/8/8/8/8/8/1R6/R5K1", mv("b2b7"), mv("e8d8"), mv("a1a8")), Mood.POINT),
                scene("Start with the forcing moves, the checks and the captures. They leave the opponent the fewest choices.", pos("4k3/8/8/8/8/8/1R6/R5K1", show("b2b8 a1a8"), show("b2b7")), Mood.EXPLAIN),
                scene("Here is a simple one. Black has only a king, on e8. White has a rook on b2 and a rook on a1. White plays the rook from b2 to b7, which closes off the whole seventh rank.", pos("4k3/8/8/8/8/8/1R6/R5K1", show(tint = "e8 b2 a1"), mv("b2b7", tint = "a7 b7 c7 d7 e7 f7 g7 h7")), Mood.EXPLAIN),
                scene("The black king can only shuffle along the back rank. Wherever he goes, the other rook comes to a8, and it is checkmate. This is called the ladder.", pos("4k3/1R6/8/8/8/8/8/R5K1 b - - 1 1", mv("e8f8"), mv("a1a8")), Mood.POINT),
                scene("Sometimes the first move is quiet, with no check at all. It takes away the last escape square, and the threat of mate cannot be stopped.", pos("7k/8/5K2/8/8/8/8/R7", mv("f6g6", tint = "g7 h7"), mv("h8g8"), mv("a1a8")), Mood.EXPLAIN)),
            puzzles("Four puzzles, mate in two. Think about their replies as well as your move. $SLIP", "mateIn2", 500 until 900, 4),
            puzzles("Four more, a little tougher. $SLIP", "mateIn2", 900..1200, 4))
    )),

    CourseLevel("chess-tactics", "Tactics", "The short tricks that win material and games.", listOf(
        lesson("fork", "The fork", "One piece attacks two at once.",
            read(
                scene("A fork is a move where one piece attacks two or more enemy pieces at the same time. The opponent can only save one.", pos("4k3/8/8/2n1b3/8/3P4/8/4K3", mv("d3d4"), show("d4c5 d4e5")), Mood.POINT),
                scene("Knights are the best forkers, because they jump in from squares nobody expects.", pos("r3k3/8/8/1N6/8/8/8/4K3", mv("b5c7"), show("c7e8 c7a8")), Mood.EXPLAIN),
                scene("Here is an example. A white knight stands on d5. The black king is on g8 and the black queen on c8. The knight jumps to e7 and gives check while also attacking the queen.", pos("2q3k1/8/8/3N4/8/8/8/6K1", show(tint = "d5 g8 c8"), mv("d5e7"), show("e7g8 e7c8")), Mood.POINT),
                scene("Black must answer the check, and the knight takes the queen next. Pawns, queens and even kings can fork too.", pos("2q3k1/4N3/8/8/8/8/8/6K1 b - - 1 1", mv("g8h8"), mv("e7c8")), Mood.EXPLAIN),
                scene("To find forks, look at your opponent's king, queen and rooks. Are any of them on squares your knight could attack together?", pos("2q3k1/8/8/3N4/8/8/8/6K1", show(tint = "g8 c8"), show("d5e7", "e7")), Mood.THINK)),
            puzzles("Five puzzles. Find the fork. $SLIP", "fork", 400 until 800, 5),
            puzzles("Five more, harder to see. $SLIP", "fork", 800..1200, 5)),

        lesson("pin", "The pin", "A piece that cannot move without losing the piece behind it.",
            read(
                scene("A pin is when a piece attacks an enemy piece that has a more valuable piece standing behind it on the same line.", pos("4k3/8/8/8/3q4/8/1n6/B3K3", show("a1d4", "b2")), Mood.POINT),
                scene("If the piece behind is the king, the pinned piece is not allowed to move at all. This is called an absolute pin.", pos("4k3/8/8/8/1b6/2N5/8/4K3", show("b4e1", "c3")), Mood.EXPLAIN),
                scene("Here is an example. A white rook stands on e1. A black knight sits on e5 and the black king on e8, with nothing else between them. The knight is pinned.", pos("4k3/8/8/4n3/8/8/8/4R1K1", show(tint = "e1 e5 e8"), show("e1e8", "e5")), Mood.EXPLAIN),
                scene("Only bishops, rooks and queens can pin, because a pin needs a long line.", pos("4k3/8/8/8/8/8/8/R1BQK3", show(tint = "c1"), show(tint = "a1"), show(tint = "d1")), Mood.EXPLAIN),
                scene("Once a piece is pinned, attack it again. Since it cannot run away, you often win it.", pos("4k3/8/8/4n3/8/8/3P4/4R1K1", show("e1e8", "e5"), mv("d2d4", "d4e5"), mv("e8d7"), mv("d4e5")), Mood.THINK)),
            puzzles("Five puzzles. Find the pin, or use one. $SLIP", "pin", 400 until 800, 5),
            puzzles("Five more. $SLIP", "pin", 800..1200, 5)),

        lesson("skewer", "The skewer", "A pin the other way round: the big piece must move first.",
            read(
                scene("A skewer also uses a long line. The difference is that the more valuable piece is in front.", pos("7r/8/5k2/8/8/8/1B6/6K1 b - - 0 1", show("b2h8", "f6 h8")), Mood.POINT),
                scene("The front piece has to move out of the way, and then you capture the piece that was behind it.", pos("7r/8/5k2/8/8/8/1B6/6K1 b - - 0 1", mv("f6e6"), mv("b2h8")), Mood.EXPLAIN),
                scene("Here is an example. A white bishop moves to b2 and gives check to a black king on f6. A black rook stands behind the king, on h8.", pos("7r/8/5k2/8/8/8/8/2B3K1", mv("c1b2"), show("b2f6 f6h8", "h8")), Mood.EXPLAIN),
                scene("The king must step off the diagonal, and then the bishop takes the rook.", pos("7r/8/5k2/8/8/8/1B6/6K1 b - - 0 1", mv("f6g6"), mv("b2h8")), Mood.EXPLAIN),
                scene("Skewers often come with a check, because a king has to move.", pos("8/8/8/8/q2k4/8/8/6KR", mv("h1h4", "h4a4"), mv("d4c5"), mv("h4a4")), Mood.THINK)),
            puzzles("Five puzzles. Find the skewer. $SLIP", "skewer", 400 until 800, 5),
            puzzles("Five more. $SLIP", "skewer", 800..1200, 5)),

        lesson("discovered", "Discovered attack", "Move one piece and let the one behind it attack.",
            read(
                scene("In a discovered attack you move a piece off a line, and a piece behind it attacks. You have made two threats with one move.", pos("4q1k1/8/8/8/8/8/4N3/4R1K1", show(tint = "e2"), mv("e2c3", "e1e8")), Mood.POINT),
                scene("It is especially strong when the piece you move makes a threat of its own, such as a check.", pos("4q1k1/8/8/8/4N3/8/8/4R1K1", mv("e4f6", "f6g8 e1e8")), Mood.EXPLAIN),
                scene("Here is an example. A white rook is on e1, and a white bishop stands in front of it on e4. The black queen is on e8, the black king on g8.", pos("4q1k1/8/8/8/4B3/8/8/4R1K1", show(tint = "e1 e4 e8 g8"), show("e1e4")), Mood.EXPLAIN),
                scene("The bishop jumps to d5. It gives check along the diagonal, and it opens the e-file so the rook attacks the queen.", pos("4q1k1/8/8/8/4B3/8/8/4R1K1", mv("e4d5"), show("d5g8 e1e8", "g8 e8")), Mood.POINT),
                scene("Black must answer the check, and White wins the queen, giving up a bishop at most.", pos("4q1k1/8/8/3B4/8/8/8/4R1K1 b - - 1 1", mv("g8h8"), mv("e1e8")), Mood.EXPLAIN)),
            puzzles("Five puzzles. Find the discovered attack. $SLIP", "discoveredAttack", 400 until 800, 5),
            puzzles("Five more. $SLIP", "discoveredAttack", 800..1200, 5)),

        lesson("back-rank", "Back rank mate", "The king trapped behind his own pawns.",
            read(
                scene("The back rank is the first row, where the king usually castles. His own pawns on the second rank stop him stepping forward.", pos("6k1/5ppp/8/8/8/8/5PPP/6K1", show(tint = "g8"), show(tint = "f7 g7 h7")), Mood.POINT),
                scene("A rook or a queen that lands on the back rank can then give checkmate, because the king has no square to go to.", pos("6k1/5ppp/8/8/8/8/5PPP/4R1K1", show("e1e8"), mv("e1e8")), Mood.EXPLAIN),
                scene("Here is an example. Black has a king on g8 and pawns on f7, g7 and h7, and no piece on the back rank. A white rook comes from e1 to e8. It is checkmate.", pos("6k1/5ppp/8/8/8/8/5PPP/4R1K1", show(tint = "g8 f7 g7 h7"), mv("e1e8")), Mood.EXPLAIN),
                scene("Guard against it by giving your own king air. Move one pawn a step, so he has a square to escape to.", pos("4r1k1/5ppp/8/8/8/8/5PPP/6K1", mv("h2h3", tint = "h2"), mv("e8e1"), mv("g1h2")), Mood.EXPLAIN),
                scene("In a puzzle, ask whether the enemy back rank is guarded. If no rook or queen defends it, the mate may be on.", pos("3r2k1/5ppp/8/8/8/8/5PPP/4R1K1", show("e1e8"), show("d8e8", "e8")), Mood.THINK)),
            puzzles("Five puzzles. Find the back rank mate. $SLIP", "backRankMate", 400 until 800, 5),
            puzzles("Five more. $SLIP", "backRankMate", 800..1200, 5)),

        lesson("hanging", "Hanging pieces", "Attacked and not defended: take it, or save yours.",
            read(
                scene("A piece is hanging when it is attacked and nothing defends it. Whoever moves next can take it for free.", pos("4k3/8/4b3/8/8/8/8/4R1K1", show("e1e6", "e6")), Mood.POINT),
                scene("Here is an example. A black bishop stands on e6, and a white rook on e1 attacks it. No black piece guards e6. The rook takes the bishop for nothing.", pos("4k3/8/4b3/8/8/8/8/4R1K1", show("e1e6", "e6"), mv("e1e6")), Mood.EXPLAIN),
                scene("Every move, ask two questions. Is anything of theirs hanging? Is anything of mine?", pos("4k3/8/4b3/8/8/1N6/8/4R1K1", show("e1e6", "e6"), show("e6b3", "b3")), Mood.THINK),
                scene("Check what the last move changed too. It may have left a piece hanging, or opened a line to one.", pos("4kn2/8/4b3/8/8/8/8/4R1K1 b - - 0 1", show("f8e6", "e6"), mv("f8g6"), show("e1e6", "e6")), Mood.EXPLAIN),
                scene("Most games at this level are decided by pieces left hanging. Spotting them is the best habit you can learn.", pos("4k3/8/4b3/8/8/8/8/4R1K1", show(tint = "e6"), mv("e1e6")), Mood.CHEER)),
            puzzles("Five puzzles. Find the piece that is hanging. $SLIP", "hangingPiece", 400 until 800, 5),
            puzzles("Five more. $SLIP", "hangingPiece", 800..1200, 5))
    )),

    CourseLevel("chess-endings", "Openings and endings", "How to start a game, and how to finish a won one.", listOf(
        lesson("opening", "The opening in three rules", "Take the centre, bring your pieces out, castle.",
            read(
                scene("You do not need to memorise lines to begin a game well. Three rules will do.", pos(START, show(tint = "d4 e4 d5 e5"), show(tint = "b1 c1 f1 g1"), show(tint = "e1 h1")), Mood.POINT),
                scene("Rule one: take the centre. Put a pawn on e4 or d4. Pieces in the centre reach more squares.", pos(START, show(tint = "d4 e4 d5 e5"), mv("e2e4", "e4d5 e4f5")), Mood.EXPLAIN),
                scene("Rule two: develop. Bring your knights and bishops out before anything else. Move each piece once, and keep the queen at home for now.", pos("rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq e6 0 2", mv("g1f3"), mv("b8c6"), mv("f1c4"), show(tint = "d1")), Mood.EXPLAIN),
                scene("Rule three: castle early. It tucks the king away and brings a rook into play, usually by the fourth or fifth move.", pos("r1bqk1nr/pppp1ppp/2n5/2b1p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4", mv("e1g1"), show(tint = "g1 f2 g2 h2")), Mood.EXPLAIN),
                scene("A game that follows all three: pawn to e4, pawn to e5, then knight to f3, knight to c6, bishop to c4, bishop to c5, and White castles.", pos(START, mv("e2e4"), mv("e7e5"), mv("g1f3"), mv("b8c6"), mv("f1c4"), mv("f8c5"), mv("e1g1"), ms = 1000), Mood.POINT),
                scene("Do not worry that your opponent will do something else. The three rules still tell you what to want.", pos(START, mv("e2e4"), mv("c7c5"), mv("g1f3"), mv("d7d6"), mv("f1c4")), Mood.EXPLAIN)),
            puzzles("Five puzzles from the opening. $SLIP", "opening", 400 until 800, 5),
            puzzles("Five more, with a trap or two. $SLIP", "opening", 800..1100, 5)),

        lesson("endgame", "King and queen against king", "The first ending to learn, and how not to stalemate.",
            read(
                scene("Late in a game you may have a king and a queen against a lone king. It is a win, and you must know how to finish it.", pos("8/8/8/4k3/8/8/8/3QK3", show(tint = "d1 e1"), show(tint = "e5")), Mood.POINT),
                scene("The idea is to push the black king to the edge with the queen, then walk your own king over to help.", pos("8/8/8/4k3/8/8/8/3QK3", show("e5e8", "a8 b8 c8 d8 e8 f8 g8 h8"), show("e1e4")), Mood.EXPLAIN),
                scene("Place the queen a knight's move away from the enemy king. It cuts off his squares, and he cannot attack her.", pos("8/8/8/4k3/8/8/8/3QK3", mv("d1d3"), show(tint = "d4 e4 d5 f5 d6")), Mood.EXPLAIN),
                scene("Here is the final picture. The black king is on e8, the white king on e6, and the white queen comes from a1 to a8. It is checkmate.", pos("4k3/8/4K3/8/8/8/8/Q7", show(tint = "e8 e6"), mv("a1a8")), Mood.POINT),
                scene("Be careful about stalemate. If the player to move has no legal move but is not in check, the game is a draw.", pos("7k/5Q2/8/8/8/8/8/K7 b - - 0 1", show(tint = "h8"), show(tint = "g8 g7 h7")), Mood.THINK),
                scene("Here is an example. The black king is on h8, and the white queen goes to f7, with the white king far away. Black has no move and is not in check, so it is a draw. Give the king a free square instead, or give check.", pos("7k/8/8/8/8/8/8/K4Q2", mv("f1f7"), show(tint = "h8 g8 g7 h7")), Mood.EXPLAIN)),
            puzzles("Five puzzles from the endgame. $SLIP", "endgame", 400 until 800, 5),
            puzzles("Five more. Mind the stalemate. $SLIP", "endgame", 800..1100, 5))
    )),
)
