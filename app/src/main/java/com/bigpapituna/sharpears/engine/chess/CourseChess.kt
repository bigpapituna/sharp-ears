package com.bigpapituna.sharpears.engine.chess

import com.bigpapituna.sharpears.engine.CourseLesson
import com.bigpapituna.sharpears.engine.CourseLevel
import com.bigpapituna.sharpears.engine.Step
import com.bigpapituna.sharpears.engine.StepKind
import com.bigpapituna.sharpears.engine.playground.Game
import com.bigpapituna.sharpears.engine.pop
import com.bigpapituna.sharpears.engine.scene
import com.bigpapituna.sharpears.engine.theory.Mood
import com.bigpapituna.sharpears.engine.theory.Scene

/**
 * The chess course (packs 2.20.0, docs/PACKS-PLAN.md): 20 short lessons in four levels. Explainers are READ steps (a caption
 * a scene); the doing is a PLAY step that carries a [Game] and no exercise: [Game.ChessReach] ("move the knight to every
 * square it can reach") and [Game.ChessPuzzle] (a theme and a rating band from assets/chess/puzzles.json). The themes are
 * Lichess's names: mateIn1, mateIn2, fork, pin, skewer, discoveredAttack, backRankMate, hangingPiece, opening, endgame.
 * Squares are written as the board names them (d4); the voice reads the text as it stands.
 * The positions in the explainers were checked with a move generator (python-chess), not by eye.
 * ponytail: scene pictures are pop-up words for now; the chess agent's board picture replaces [sc] when it exists.
 */
private fun lesson(id: String, title: String, summary: String, vararg steps: Step) = CourseLesson("chess-$id", title, summary, steps.toList())

/** A scene: the caption the pup says over a few big words (the picture, until the board has its own). */
private fun sc(caption: String, vararg words: String, mood: Mood = Mood.EXPLAIN) = scene(caption, pop(*words), mood)

private fun read(vararg scenes: Scene) = Step(StepKind.READ, scenes.joinToString(" ") { it.caption }, scenes = scenes.toList())

private fun reach(text: String, piece: String, from: String) = Step(StepKind.PLAY, text, null, game = Game.ChessReach(piece = piece, from = from))

private fun puzzles(text: String, theme: String, rating: IntRange, count: Int) =
    Step(StepKind.PLAY, text, null, game = Game.ChessPuzzle(theme = theme, rating = rating, count = count))

private const val SLIP = "One slip a puzzle is fine."

val COURSE_CHESS: List<CourseLevel> = listOf(
    CourseLevel("chess-pieces", "The board and the pieces", "The squares, the six pieces and how each one moves.", listOf(
        lesson("board", "The board and its squares", "Eight files, eight ranks, and a name for every square.",
            read(
                sc("A chess board has 64 squares, eight rows of eight, light and dark taking turns.", "64 squares", "8 by 8"),
                sc("The columns are called files. They are named a to h, from left to right as White sees the board.", "a b c d", "e f g h", mood = Mood.POINT),
                sc("The rows are called ranks. They are numbered 1 to 8, starting on White's side.", "1", "2", "3", "8"),
                sc("A square is named by its file, then its rank. The corner on White's left is a1, and the one beside it is b1.", "a1", "b1", mood = Mood.POINT),
                sc("Set the board so there is a light square in each player's right-hand corner.", "Light square", "on your right"),
                sc("White takes the bottom two ranks and Black the top two. On the back rank the rooks go in the corners, then knights, then bishops.", "Rook", "Knight", "Bishop"),
                sc("The queen goes on the square of her own colour, so the white queen starts on d1, a light square. The king goes beside her on e1.", "Queen on her colour", "d1", "e1")),
            read(
                sc("The pawns fill the second rank for White and the seventh for Black.", "Pawns", "2nd rank", "7th rank"),
                sc("White always moves first, and then you take turns, one move each. You can never pass.", "White first", "One move each", mood = Mood.POINT)),
            reach("A first walk around the board. The rook starts on a1. Move it to every square it can reach, and say each square's name as you go.", "R", "a1")),

        lesson("king", "The king", "One step in any direction, and never into danger.",
            read(
                sc("The king is the piece the whole game is about. Lose him to checkmate and the game is over.", "King", "Worth the game", mood = Mood.POINT),
                sc("He moves one square in any direction: forwards, backwards, sideways or diagonally.", "One square", "Any direction"),
                sc("He captures by moving onto an enemy piece, just as the others do.", "Capture", "Move onto it"),
                sc("But the king can never move onto a square the enemy attacks. For that reason, two kings can never stand side by side.", "Not into attack", "Kings apart", mood = Mood.POINT),
                sc("The king is slow and precious. Early in the game you will tuck him away behind his pawns.", "Slow", "Keep him safe")),
            reach("The king starts on d4, in the middle. Move him to every square he can reach.", "K", "d4"),
            reach("Now the king in a corner, on a1. How many squares does he have?", "K", "a1")),

        lesson("queen", "The queen", "Any distance in a straight line, the strongest piece on the board.",
            read(
                sc("The queen is the strongest piece. She is worth about nine pawns.", "Queen", "About 9 pawns", mood = Mood.POINT),
                sc("She slides any number of squares along a file, along a rank or along a diagonal.", "File", "Rank", "Diagonal"),
                sc("She can never jump over a piece. If one of her own is in the way she stops short, and if an enemy is in the way she can capture it and stop there.", "No jumping", "Stop at a piece"),
                sc("A good way to remember it: the queen moves like a rook and a bishop put together.", "Rook", "plus", "Bishop")),
            reach("The queen starts on d4. Move her to every square she can reach.", "Q", "d4")),

        lesson("rook", "The rook", "Along the files and ranks, as far as the road is clear.",
            read(
                sc("The rook slides any number of squares in a straight line, along a file or a rank, never on a diagonal.", "File", "Rank", "Straight lines", mood = Mood.POINT),
                sc("Like the queen, he cannot jump. He stops before his own pieces and may capture the first enemy piece in his way.", "No jumping", "Capture the first piece"),
                sc("A rook is worth about five pawns. He is strongest on an open file, a file with no pawns on it.", "About 5 pawns", "Open file")),
            reach("The rook starts on d4. Move him to every square he can reach.", "R", "d4"),
            reach("Now the rook on h1, in the corner.", "R", "h1")),

        lesson("bishop", "The bishop", "Along the diagonals, always on the same colour.",
            read(
                sc("The bishop slides any number of squares along a diagonal. He cannot jump over pieces.", "Diagonals", "No jumping", mood = Mood.POINT),
                sc("A bishop stays on one colour of square for the whole game. One of your bishops runs on light squares and the other on dark ones.", "Light bishop", "Dark bishop"),
                sc("A bishop is worth about three pawns. Two bishops together cover every square on the board between them.", "About 3 pawns", "A pair covers both colours")),
            reach("The bishop starts on d4. Move him to every square he can reach.", "B", "d4"),
            reach("Now a bishop on c1, where it starts the game.", "B", "c1")),

        lesson("knight", "The knight", "The L-shaped jump, and the only piece that leaps.",
            read(
                sc("The knight moves in an L: two squares in a straight line, then one square to the side.", "Two forward", "One across", "An L", mood = Mood.POINT),
                sc("He is the only piece that jumps. Other pieces, yours or the enemy's, are no obstacle.", "Jumps", "Nothing blocks him"),
                sc("A knight always lands on the opposite colour from the one he left.", "Light to dark", "Dark to light"),
                sc("A knight is worth about three pawns. In the middle of the board he reaches eight squares, but in a corner only two, so bring him to the centre.", "About 3 pawns", "8 in the centre", "2 in the corner")),
            reach("The knight starts on d4. Move him to every square he can reach.", "N", "d4"),
            reach("Now the knight in the corner, on a1.", "N", "a1")),

        lesson("pawn", "The pawn", "Forward one step, capture on the diagonal, and a crown at the far end.",
            read(
                sc("A pawn moves straight forward, one square at a time, and never backwards.", "Forward only", "One square", mood = Mood.POINT),
                sc("From its starting square, a pawn may move two squares forward instead of one, if both squares are empty.", "First move", "One or two"),
                sc("A pawn captures differently from how it moves. It takes one square diagonally forward, never straight ahead.", "Captures diagonally", "Blocked head on"),
                sc("When a pawn reaches the far rank it promotes. You swap it for a queen, a rook, a bishop or a knight, and almost always you choose the queen.", "Promotion", "Queen"),
                sc("That is why a pawn is worth only one point, yet a pawn close to the far rank can be worth a great deal more.", "1 point", "More near the end", mood = Mood.CHEER)),
            reach("The pawn starts on e2. Move it to every square it can reach.", "P", "e2")),

        lesson("castling", "Castling and en passant", "Two special moves: the king's shelter, and the pawn that is taken in passing.",
            read(
                sc("Castling is the one move where two pieces move at once. The king steps two squares towards a rook, and the rook jumps to the other side of him.", "Castling", "King and rook", mood = Mood.POINT),
                sc("On the short side, the king goes from e1 to g1 and the rook from h1 to f1. On the long side, the king goes to c1 and the rook from a1 to d1.", "Short: g1 and f1", "Long: c1 and d1"),
                sc("You can castle only if neither the king nor that rook has moved before, and there is nothing between them.", "Not moved", "Clear path"),
                sc("You cannot castle out of check, through a square the enemy attacks, or into check.", "Not out of check", "Not through attack"),
                sc("It is worth the trouble. The king reaches safety and the rook comes into the game, in one move.", "Safe king", "Active rook"),
                sc("The other special move is en passant, which is French for in passing.", "En passant"),
                sc("Say your pawn stands on the fifth rank, and an enemy pawn on the next file jumps two squares to land beside you. You may capture it as if it had moved just one square.", "Pawn jumps two", "Lands beside you", "Take it as if it moved one", mood = Mood.POINT),
                sc("You must do it right away. If you wait a move, the chance is gone.", "Now or never")),
            puzzles("A warm-up with all the pieces. Three checkmates in one move. $SLIP", "mateIn1", 400..600, 3))
    )),

    CourseLevel("chess-mating", "Check and mate", "Giving check, escaping it, and ending the game.", listOf(
        lesson("check", "Check", "When the king is attacked, you must answer at once.",
            read(
                sc("A king that is attacked is in check. A player in check must get out of it on that very move.", "Check", "Answer now", mood = Mood.POINT),
                sc("There are three ways out. Move the king to a safe square, put a piece in the way, or capture the piece that gives check.", "Run", "Block", "Capture"),
                sc("You cannot block a check from a knight, because it jumps. Against a knight, you move the king or take the knight.", "Knights cannot be blocked"),
                sc("If two pieces give check at once, it is a double check. Only a king move helps then.", "Double check", "King must move"),
                sc("You may never make a move that leaves your own king in check, or puts him there.", "Never leave him in check", mood = Mood.POINT)),
            puzzles("These three all end in a check that has no answer. Find the move. $SLIP", "mateIn1", 400..500, 3)),

        lesson("mate-1", "Checkmate in one", "Check, with no way out.",
            read(
                sc("Checkmate is a check the player cannot answer. The game is over, and the player who gave it wins.", "Checkmate", "Game over", mood = Mood.POINT),
                sc("To see if it is mate, ask three questions. Can the king move to a safe square? Can the checking piece be captured? Can anything block the check?", "Can he run?", "Can it be taken?", "Can it be blocked?", mood = Mood.THINK),
                sc("If every answer is no, it is checkmate.", "No, no, no", "Checkmate"),
                sc("A common pattern: a queen next to the king, with a second piece protecting her. The king cannot take the queen, so he has nowhere to go.", "Queen beside the king", "A protector behind her"),
                sc("Another: two rooks on neighbouring ranks push the king to the edge, one rank at a time, until one gives mate on the last rank.", "Two rooks", "Step by step", "Mate at the edge")),
            puzzles("Five checkmates in one move. Look at every check you could give. $SLIP", "mateIn1", 400..700, 5)),

        lesson("mate-1b", "Harder mates in one", "The checks that are easy to miss.",
            read(
                sc("The key to a mate in one is to list every check you can give, with every piece, and test each one with the three questions.", "List every check", "Test each", mood = Mood.THINK),
                sc("There are rarely more than a handful of checks, so it takes only a few seconds.", "A handful of checks"),
                sc("Look for the smothered mate. Say the black king is on h8, a rook on g8 and pawns on g7 and h7. A white knight landing on f7 gives check, and his own pieces block every square.", "Smothered mate", "Knight on f7", mood = Mood.POINT),
                sc("Look for the queen with support. Say the black king is on h8 and a white bishop on b2 watches the long diagonal. A white queen landing on g7 is protected by the bishop, and it is mate.", "Queen on g7", "Bishop behind her"),
                sc("And watch for checks made by a piece uncovering another one. That comes up again soon.", "Discovered checks", "Coming up")),
            puzzles("Five more mates in one, a little harder. $SLIP", "mateIn1", 700..1000, 5),
            puzzles("One more set of five. Take your time over each one. $SLIP", "mateIn1", 700..1000, 5)),

        lesson("mate-2", "Checkmate in two", "One forcing move, then mate whatever they do.",
            read(
                sc("In a mate in two, you move, your opponent makes any reply, and you give checkmate. It has to work against every reply they have.", "You move", "They reply", "You mate", mood = Mood.POINT),
                sc("Start with the forcing moves, the checks and the captures. They leave the opponent the fewest choices.", "Checks first", "Then captures"),
                sc("Here is a simple one. Black has only a king, on e8. White has a rook on b2 and a rook on a1. White plays the rook from b2 to b7, which closes off the whole seventh rank.", "King on e8", "Rooks on b2 and a1", "Rook to b7"),
                sc("The black king can only shuffle along the back rank. Wherever he goes, the other rook comes to a8, and it is checkmate. This is called the ladder.", "Rook to a8", "Checkmate", "The ladder", mood = Mood.POINT),
                sc("Sometimes the first move is quiet, with no check at all. It takes away the last escape square, and the threat of mate cannot be stopped.", "A quiet move", "Threat of mate")),
            puzzles("Four puzzles, mate in two. Think about their replies as well as your move. $SLIP", "mateIn2", 500..900, 4),
            puzzles("Four more, a little tougher. $SLIP", "mateIn2", 900..1200, 4))
    )),

    CourseLevel("chess-tactics", "Tactics", "The short tricks that win material and games.", listOf(
        lesson("fork", "The fork", "One piece attacks two at once.",
            read(
                sc("A fork is a move where one piece attacks two or more enemy pieces at the same time. The opponent can only save one.", "One attacker", "Two targets", mood = Mood.POINT),
                sc("Knights are the best forkers, because they jump in from squares nobody expects.", "Knights fork well"),
                sc("Here is an example. A white knight stands on d5. The black king is on g8 and the black queen on c8. The knight jumps to e7 and gives check while also attacking the queen.", "Knight on d5", "King g8, queen c8", "Knight to e7", mood = Mood.POINT),
                sc("Black must answer the check, and the knight takes the queen next. Pawns, queens and even kings can fork too.", "Answer the check", "Win the queen"),
                sc("To find forks, look at your opponent's king, queen and rooks. Are any of them on squares your knight could attack together?", "King, queen, rooks", "One square that hits two", mood = Mood.THINK)),
            puzzles("Five puzzles. Find the fork. $SLIP", "fork", 400..800, 5),
            puzzles("Five more, harder to see. $SLIP", "fork", 800..1200, 5)),

        lesson("pin", "The pin", "A piece that cannot move without losing the piece behind it.",
            read(
                sc("A pin is when a piece attacks an enemy piece that has a more valuable piece standing behind it on the same line.", "Attacker", "Front piece", "Piece behind", mood = Mood.POINT),
                sc("If the piece behind is the king, the pinned piece is not allowed to move at all. This is called an absolute pin.", "Pinned to the king", "Cannot move"),
                sc("Here is an example. A white rook stands on e1. A black knight sits on e5 and the black king on e8, with nothing else between them. The knight is pinned.", "Rook on e1", "Knight on e5", "King on e8"),
                sc("Only bishops, rooks and queens can pin, because a pin needs a long line.", "Bishop", "Rook", "Queen"),
                sc("Once a piece is pinned, attack it again. Since it cannot run away, you often win it.", "Pile on", "Win the pinned piece", mood = Mood.THINK)),
            puzzles("Five puzzles. Find the pin, or use one. $SLIP", "pin", 400..800, 5),
            puzzles("Five more. $SLIP", "pin", 800..1200, 5)),

        lesson("skewer", "The skewer", "A pin the other way round: the big piece must move first.",
            read(
                sc("A skewer also uses a long line. The difference is that the more valuable piece is in front.", "Valuable piece in front", mood = Mood.POINT),
                sc("The front piece has to move out of the way, and then you capture the piece that was behind it.", "Front piece moves", "Take what is behind"),
                sc("Here is an example. A white bishop moves to b2 and gives check to a black king on f6. A black rook stands behind the king, on h8.", "Bishop to b2", "King on f6", "Rook on h8"),
                sc("The king must step off the diagonal, and then the bishop takes the rook.", "King moves", "Bishop takes the rook"),
                sc("Skewers often come with a check, because a king has to move.", "Check forces the move", mood = Mood.THINK)),
            puzzles("Five puzzles. Find the skewer. $SLIP", "skewer", 400..800, 5),
            puzzles("Five more. $SLIP", "skewer", 800..1200, 5)),

        lesson("discovered", "Discovered attack", "Move one piece and let the one behind it attack.",
            read(
                sc("In a discovered attack you move a piece off a line, and a piece behind it attacks. You have made two threats with one move.", "Move away", "Uncover", "Two threats", mood = Mood.POINT),
                sc("It is especially strong when the piece you move makes a threat of its own, such as a check.", "Move with a threat", "Check"),
                sc("Here is an example. A white rook is on e1, and a white bishop stands in front of it on e4. The black queen is on e8, the black king on g8.", "Rook on e1", "Bishop on e4", "Queen e8, king g8"),
                sc("The bishop jumps to d5. It gives check along the diagonal, and it opens the e-file so the rook attacks the queen.", "Bishop to d5", "Check", "Rook attacks the queen", mood = Mood.POINT),
                sc("Black must answer the check, and White wins the queen, giving up a bishop at most.", "Answer the check", "Win the queen")),
            puzzles("Five puzzles. Find the discovered attack. $SLIP", "discoveredAttack", 400..800, 5),
            puzzles("Five more. $SLIP", "discoveredAttack", 800..1200, 5)),

        lesson("back-rank", "Back rank mate", "The king trapped behind his own pawns.",
            read(
                sc("The back rank is the first row, where the king usually castles. His own pawns on the second rank stop him stepping forward.", "Back rank", "Pawns in front", mood = Mood.POINT),
                sc("A rook or a queen that lands on the back rank can then give checkmate, because the king has no square to go to.", "Rook or queen", "Mate on the back rank"),
                sc("Here is an example. Black has a king on g8 and pawns on f7, g7 and h7, and no piece on the back rank. A white rook comes from e1 to e8. It is checkmate.", "King on g8", "Pawns f7, g7, h7", "Rook to e8", "Mate"),
                sc("Guard against it by giving your own king air. Move one pawn a step, so he has a square to escape to.", "Make a window", "One pawn move"),
                sc("In a puzzle, ask whether the enemy back rank is guarded. If no rook or queen defends it, the mate may be on.", "Is the back rank guarded?", mood = Mood.THINK)),
            puzzles("Five puzzles. Find the back rank mate. $SLIP", "backRankMate", 400..800, 5),
            puzzles("Five more. $SLIP", "backRankMate", 800..1200, 5)),

        lesson("hanging", "Hanging pieces", "Attacked and not defended: take it, or save yours.",
            read(
                sc("A piece is hanging when it is attacked and nothing defends it. Whoever moves next can take it for free.", "Attacked", "Not defended", "Free", mood = Mood.POINT),
                sc("Here is an example. A black bishop stands on e6, and a white rook on e1 attacks it. No black piece guards e6. The rook takes the bishop for nothing.", "Bishop on e6", "Rook on e1", "Nobody guards it"),
                sc("Every move, ask two questions. Is anything of theirs hanging? Is anything of mine?", "Theirs?", "Mine?", mood = Mood.THINK),
                sc("Check what the last move changed too. It may have left a piece hanging, or opened a line to one.", "What did they just do?"),
                sc("Most games at this level are decided by pieces left hanging. Spotting them is the best habit you can learn.", "Look first", mood = Mood.CHEER)),
            puzzles("Five puzzles. Find the piece that is hanging. $SLIP", "hangingPiece", 400..800, 5),
            puzzles("Five more. $SLIP", "hangingPiece", 800..1200, 5))
    )),

    CourseLevel("chess-endings", "Openings and endings", "How to start a game, and how to finish a won one.", listOf(
        lesson("opening", "The opening in three rules", "Take the centre, bring your pieces out, castle.",
            read(
                sc("You do not need to memorise lines to begin a game well. Three rules will do.", "Three rules", mood = Mood.POINT),
                sc("Rule one: take the centre. Put a pawn on e4 or d4. Pieces in the centre reach more squares.", "Centre", "e4 or d4"),
                sc("Rule two: develop. Bring your knights and bishops out before anything else. Move each piece once, and keep the queen at home for now.", "Knights and bishops out", "Queen waits"),
                sc("Rule three: castle early. It tucks the king away and brings a rook into play, usually by the fourth or fifth move.", "Castle", "King safe"),
                sc("A game that follows all three: pawn to e4, pawn to e5, then knight to f3, knight to c6, bishop to c4, bishop to c5, and White castles.", "e4  e5", "Nf3  Nc6", "Bc4  Bc5", "Castle", mood = Mood.POINT),
                sc("Do not worry that your opponent will do something else. The three rules still tell you what to want.", "Stay with the rules")),
            puzzles("Five puzzles from the opening. $SLIP", "opening", 400..800, 5),
            puzzles("Five more, with a trap or two. $SLIP", "opening", 800..1100, 5)),

        lesson("endgame", "King and queen against king", "The first ending to learn, and how not to stalemate.",
            read(
                sc("Late in a game you may have a king and a queen against a lone king. It is a win, and you must know how to finish it.", "King and queen", "Against a king", mood = Mood.POINT),
                sc("The idea is to push the black king to the edge with the queen, then walk your own king over to help.", "Queen pushes", "King follows"),
                sc("Place the queen a knight's move away from the enemy king. It cuts off his squares, and he cannot attack her.", "A knight's move away", "Cuts off the king"),
                sc("Here is the final picture. The black king is on e8, the white king on e6, and the white queen comes from a1 to a8. It is checkmate.", "Black king e8", "White king e6", "Queen to a8", "Mate", mood = Mood.POINT),
                sc("Be careful about stalemate. If the player to move has no legal move but is not in check, the game is a draw.", "No move, no check", "Draw", mood = Mood.THINK),
                sc("Here is an example. The black king is on h8, and the white queen goes to f7, with the white king far away. Black has no move and is not in check, so it is a draw. Give the king a free square instead, or give check.", "Black king h8", "Queen to f7", "Stalemate")),
            puzzles("Five puzzles from the endgame. $SLIP", "endgame", 400..800, 5),
            puzzles("Five more. Mind the stalemate. $SLIP", "endgame", 800..1100, 5))
    )),
)
