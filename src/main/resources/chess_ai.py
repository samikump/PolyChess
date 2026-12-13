# PolyChess - Python AI Engine
# Integrated with JS Rule Engine via GraalVM

import random

PIECE_VALUES = {
    'P': 100, 'N': 320, 'B': 330, 'R': 500, 'Q': 900, 'K': 20000,
    'p': -100, 'n': -320, 'b': -330, 'r': -500, 'q': -900, 'k': -20000
}

# Center control weights
CENTER_WEIGHTS = [
    [0, 0, 0, 0, 0, 0, 0, 0],
    [0, 0, 0, 0, 0, 0, 0, 0],
    [0, 0, 10, 10, 10, 10, 0, 0],
    [0, 0, 10, 20, 20, 10, 0, 0],
    [0, 0, 10, 20, 20, 10, 0, 0],
    [0, 0, 10, 10, 10, 10, 0, 0],
    [0, 0, 0, 0, 0, 0, 0, 0],
    [0, 0, 0, 0, 0, 0, 0, 0]
]

# Professional Opening Book
OPENING_BOOK = {
    "": ["c2c4", "e2e4", "d2d4"], # Three most common first moves for White
    "c2c4": ["g8f6", "e7e5"], # English, two most common moves for Black
    "e2e4": ["e7e6", "e7e5", "c7c5", "g8f6"], # King's Pawn, four most common moves for Black
    "d2d4": ["g8f6", "d7d5"], # Queen's Pawn, two most common moves for Black
    
    # Specific Lines
    "c2c4 g8f6": ["g1f3"], # English, Anglo-Indian Defense
    "c2c4 e7e5": ["b1c3"], # English, Reversed Sicilian
    "e2e4 e7e6": ["d2d4"], # French
    "e2e4 e7e6 d2d4 d7d5": ["b1c3", "e4e5", "d4e5"], # French Main Lines
    "e2e4 e7e5": ["g1f3", "f2f4"], # King's Pawn, King's Knight and King's Gambit continuation
    "e2e4 e7e5 g1f3 b8c6": ["f1c4", "f1b5", "d2d4"], # Italian, Spanish, Scotch
    "e2e4 e7e5 f2f4": ["e5f4"], # King's Gambit Accepted
    "d2d4 g8f6 c2c4": ["g7g6", "e7e6"], # Indian Defense
    "d2d4 g8f6 c2c4 g7g6": ["b1c3"], # King's Indian Defense
    "d2d4 g8f6 c2c4 e7e6": ["b1c3"], # Nimzo-Indian Defense
    "d2d4 g8f6 c2c4 e7e6 b1c3 f8b4": ["e2e3"], # Nimzo-Indian Defense Main
    "d2d4 d7d5 c2c4": ["d5c4", "e7e6"], # Queen's Gambit
    "d2d4 d7d5 c2c4 d5c4": ["g1f3"], # Queen's Gambit Accepted
    "d2d4 d7d5 c2c4 e7e6": ["b1c3"], # Queen's Gambit Declined
    "e2e4 e7e5 g1f3": ["g8f6"], # Russian
    "e2e4 e7e5 g1f3 b8c6": ["d2d4"], # Scotch
    "e2e4 c7c5": ["c2c3", "b1c3", "g1f3"], # Sicilian
    "e2e4 c7c5 c2c3": ["d7d5"], # Sicilian, Alapin Variation
    "e2e4 c7c5 b1c3": ["b8c6"], # Sicilian, Closed
    "e2e4 c7c5 g1f3": ["d7d6", "e7e6", "b8c6"], # Sicilian, Open
    "e2e4 e7e5 g1f3 b8c6": ["f1b5"], # Spanish
    "e2e4 e7e5 g1f3 b8c6 f1b5": ["g8f6"], # Spanish, Berlin Defense
    "e2e4 e7e5 g1f3 b8c6 fib5": ["a7a6"], # Spanish, Classic
    "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6": ["b5a4"] # Spanish, Classic
}

# Internal board state (synced with JS via Java)
board_state = []
move_history = []

def evaluate_board(board):
    score = 0
    for r in range(8):
        for c in range(8):
            piece = board[r][c]
            if piece != '.':
                score += PIECE_VALUES.get(piece, 0)
                if piece.isupper():
                    score += CENTER_WEIGHTS[r][c]
                else:
                    score -= CENTER_WEIGHTS[r][c]
    return score

def apply_move(board, move_str):
    new_board = [row[:] for row in board]
    fc = ord(move_str[0]) - 97
    fr = 8 - int(move_str[1])
    tc = ord(move_str[2]) - 97
    tr = 8 - int(move_str[3])
    new_board[tr][tc] = new_board[fr][fc]
    new_board[fr][fc] = '.'
    return new_board

def minimax(board, depth, alpha, beta, maximizing_player, js_engine):
    if depth == 0:
        return evaluate_board(board)
    
    # Use JS engine for legal moves to ensure correctness
    color = 'w' if maximizing_player else 'b'
    moves = js_engine.getAllLegalMovesFor(board, color)
    
    if not moves:
        if js_engine.isKingInCheck(board, color):
            return -200000 if maximizing_player else 200000 # Checkmate
        return 0 # Stalemate

    if maximizing_player:
        max_eval = -float('inf')
        for move in moves:
            new_board = apply_move(board, move)
            eval = minimax(new_board, depth - 1, alpha, beta, False, js_engine)
            max_eval = max(max_eval, eval)
            alpha = max(alpha, eval)
            if beta <= alpha:
                break
        return max_eval
    else:
        min_eval = float('inf')
        for move in moves:
            new_board = apply_move(board, move)
            eval = minimax(new_board, depth - 1, alpha, beta, True, js_engine)
            min_eval = min(min_eval, eval)
            beta = min(beta, eval)
            if beta <= alpha:
                break
        return min_eval

def sync_board(new_board_data, last_move):
    global board_state, move_history
    if last_move:
        move_history.append(last_move)
    
    board_state = []
    for r in range(8):
        row = []
        for c in range(8):
            val = new_board_data[r][c]
            if not val:
                row.append('.')
            else:
                color = val[0]
                type = val[1]
                row.append(type if color == 'w' else type.lower())
        board_state.append(row)

def get_best_move_str(ai_color, js_engine):
    global board_state, move_history
    
    # Check Opening Book
    history_str = " ".join(move_history)
    if history_str in OPENING_BOOK:
        options = OPENING_BOOK[history_str]
        move = random.choice(options)
        move_history.append(move)
        return move

    # Calculate AI move
    is_white = ai_color == 'w'
    moves = js_engine.getAllLegalMovesFor(board_state, ai_color)
    
    if not moves:
        return "0000"

    best_move = None
    if is_white:
        max_eval = -float('inf')
        for move in moves:
            new_board = apply_move(board_state, move)
            eval = minimax(new_board, 2, -float('inf'), float('inf'), False, js_engine)
            if eval > max_eval:
                max_eval = eval
                best_move = move
    else:
        min_eval = float('inf')
        for move in moves:
            new_board = apply_move(board_state, move)
            eval = minimax(new_board, 2, -float('inf'), float('inf'), True, js_engine)
            if eval < min_eval:
                min_eval = eval
                best_move = move
    
    if best_move:
        move_history.append(best_move)
        return best_move
    return "0000"
