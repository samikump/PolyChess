/**
 * PolyChess - Pure Logic Chessboard Engine (JavaScript)
 * Full Chess Rules Implementation with SAN support.
 */

let board = [];
let turn = 'w';
let castlingRights = { wK: true, wQ: true, bK: true, bQ: true };
let enPassantTarget = null;
let halfMoveClock = 0;
let fullMoveNumber = 1;
let history = [];

function resetGame() {
    board = [
        ['r', 'n', 'b', 'q', 'k', 'b', 'n', 'r'],
        ['p', 'p', 'p', 'p', 'p', 'p', 'p', 'p'],
        ['.', '.', '.', '.', '.', '.', '.', '.'],
        ['.', '.', '.', '.', '.', '.', '.', '.'],
        ['.', '.', '.', '.', '.', '.', '.', '.'],
        ['.', '.', '.', '.', '.', '.', '.', '.'],
        ['P', 'P', 'P', 'P', 'P', 'P', 'P', 'P'],
        ['R', 'N', 'B', 'Q', 'K', 'B', 'N', 'R']
    ];
    turn = 'w';
    castlingRights = { wK: true, wQ: true, bK: true, bQ: true };
    enPassantTarget = null;
    halfMoveClock = 0;
    fullMoveNumber = 1;
    history = [getFen()];
}

resetGame();

function getBoardState() {
    let state = [];
    for (let r = 0; r < 8; r++) {
        let row = [];
        for (let c = 0; c < 8; c++) {
            let p = board[r][c];
            if (p === '.') {
                row.push("");
            } else {
                let color = (p === p.toUpperCase()) ? "w" : "b";
                row.push(color + p.toUpperCase());
            }
        }
        state.push(row);
    }
    return state;
}

function getFen() {
    let fen = "";
    for (let r = 0; r < 8; r++) {
        let empty = 0;
        for (let c = 0; c < 8; c++) {
            if (board[r][c] === '.') {
                empty++;
            } else {
                if (empty > 0) { fen += empty; empty = 0; }
                fen += board[r][c];
            }
        }
        if (empty > 0) fen += empty;
        if (r < 7) fen += "/";
    }
    fen += ` ${turn} `;
    let castling = "";
    if (castlingRights.wK) castling += "K";
    if (castlingRights.wQ) castling += "Q";
    if (castlingRights.bK) castling += "k";
    if (castlingRights.bQ) castling += "q";
    fen += (castling || "-") + " ";
    fen += (enPassantTarget || "-") + " ";
    fen += `${halfMoveClock} ${fullMoveNumber}`;
    return fen;
}

function toAlgebraic(moveStr) {
    const fromC = moveStr.charCodeAt(0) - 97;
    const fromR = 8 - parseInt(moveStr[1]);
    const toC = moveStr.charCodeAt(2) - 97;
    const toR = 8 - parseInt(moveStr[3]);
    const piece = board[fromR][fromC];
    const target = board[toR][toC];
    const pType = piece.toUpperCase();

    if (pType === 'K' && Math.abs(toC - fromC) === 2) {
        return toC === 6 ? "O-O" : "O-O-O";
    }

    let san = "";
    if (pType !== 'P') {
        san += pType;
        // Disambiguation
        let others = [];
        for (let r = 0; r < 8; r++) {
            for (let c = 0; c < 8; c++) {
                if (board[r][c] === piece && (r !== fromR || c !== fromC)) {
                    if (isValidMove(String.fromCharCode(97 + c) + (8 - r) + moveStr.substring(2))) {
                        others.push({r, c});
                    }
                }
            }
        }
        if (others.length > 0) {
            let sameFile = others.some(o => o.c === fromC);
            let sameRank = others.some(o => o.r === fromR);
            if (!sameFile) san += moveStr[0];
            else if (!sameRank) san += moveStr[1];
            else san += moveStr.substring(0, 2);
        }
    }

    if (target !== '.' || (pType === 'P' && moveStr.substring(2) === enPassantTarget)) {
        if (pType === 'P') san += moveStr[0];
        san += "x";
    }

    san += moveStr.substring(2, 4);

    // Promotion
    if (pType === 'P' && (toR === 0 || toR === 7)) {
        const promo = moveStr.length > 4 ? moveStr[4].toUpperCase() : 'Q';
        san += "=" + promo;
    }

    // Check/Mate
    const tempBoard = board.map(row => [...row]);
    const promo = moveStr.length > 4 ? moveStr[4] : null;
    simulateMove(tempBoard, fromR, fromC, toR, toC, promo);
    const nextTurn = turn === 'w' ? 'b' : 'w';
    if (isKingInCheck(tempBoard, nextTurn)) {
        const hasMoves = getAllLegalMovesFor(tempBoard, nextTurn).length > 0;
        san += hasMoves ? "+" : "#";
    }

    return san;
}

function isValidMove(moveStr) {
    if (!moveStr || moveStr.length < 4) return false;
    const fromC = moveStr.charCodeAt(0) - 97;
    const fromR = 8 - parseInt(moveStr[1]);
    const toC = moveStr.charCodeAt(2) - 97;
    const toR = 8 - parseInt(moveStr[3]);

    if (fromR < 0 || fromR > 7 || fromC < 0 || fromC > 7 || toR < 0 || toR > 7 || toC < 0 || toC > 7) return false;
    const piece = board[fromR][fromC];
    if (piece === '.' || (piece === piece.toUpperCase() ? 'w' : 'b') !== turn) return false;

    const target = board[toR][toC];
    if (target !== '.' && (piece === piece.toUpperCase()) === (target === target.toUpperCase())) return false;

    if (!isPieceMoveLegal(piece, fromR, fromC, toR, toC)) return false;

    const tempBoard = board.map(row => [...row]);
    const promo = moveStr.length > 4 ? moveStr[4] : null;
    simulateMove(tempBoard, fromR, fromC, toR, toC, promo);
    if (isKingInCheck(tempBoard, turn)) return false;

    return true;
}

function isPieceMoveLegal(piece, fr, fc, tr, tc) {
    const dr = tr - fr;
    const dc = tc - fc;
    const adr = Math.abs(dr);
    const adc = Math.abs(dc);
    const p = piece.toLowerCase();

    switch (p) {
        case 'p':
            const dir = piece === 'P' ? -1 : 1;
            const startR = piece === 'P' ? 6 : 1;
            if (dc === 0 && board[tr][tc] === '.') {
                if (dr === dir) return true;
                if (fr === startR && dr === 2 * dir && board[fr + dir][fc] === '.') return true;
            }
            if (adc === 1 && dr === dir) {
                if (board[tr][tc] !== '.') return true;
                if (enPassantTarget === String.fromCharCode(97 + tc) + (8 - tr)) return true;
            }
            return false;
        case 'n': return (adr === 2 && adc === 1) || (adr === 1 && adc === 2);
        case 'b': return adr === adc && isPathClear(fr, fc, tr, tc);
        case 'r': return (dr === 0 || dc === 0) && isPathClear(fr, fc, tr, tc);
        case 'q': return (adr === adc || dr === 0 || dc === 0) && isPathClear(fr, fc, tr, tc);
        case 'k':
            if (adr <= 1 && adc <= 1) return true;
            if (dr === 0 && adc === 2) {
                if (isKingInCheck(board, turn)) return false;
                if (piece === 'K' && fr === 7 && fc === 4) {
                    if (tc === 6 && castlingRights.wK && isPathClear(7, 4, 7, 7) && !isKingInCheckAfter(7, 4, 7, 5)) return true;
                    if (tc === 2 && castlingRights.wQ && isPathClear(7, 4, 7, 0) && !isKingInCheckAfter(7, 4, 7, 3)) return true;
                }
                if (piece === 'k' && fr === 0 && fc === 4) {
                    if (tc === 6 && castlingRights.bK && isPathClear(0, 4, 0, 7) && !isKingInCheckAfter(0, 4, 0, 5)) return true;
                    if (tc === 2 && castlingRights.bQ && isPathClear(0, 4, 0, 0) && !isKingInCheckAfter(0, 4, 0, 3)) return true;
                }
            }
            return false;
    }
    return false;
}

function isKingInCheckAfter(fr, fc, tr, tc) {
    const temp = board.map(row => [...row]);
    simulateMove(temp, fr, fc, tr, tc);
    return isKingInCheck(temp, turn);
}

function isPathClear(fr, fc, tr, tc) {
    const dr = Math.sign(tr - fr);
    const dc = Math.sign(tc - fc);
    let r = fr + dr;
    let c = fc + dc;
    while (r !== tr || c !== tc) {
        if (board[r][c] !== '.') return false;
        r += dr;
        c += dc;
    }
    return true;
}

function isKingInCheck(b, color) {
    let kr, kc;
    const king = color === 'w' ? 'K' : 'k';
    for (let r = 0; r < 8; r++) {
        for (let c = 0; c < 8; c++) {
            if (b[r][c] === king) { kr = r; kc = c; break; }
        }
    }
    if (kr === undefined) return false;
    for (let r = 0; r < 8; r++) {
        for (let c = 0; c < 8; c++) {
            const p = b[r][c];
            if (p !== '.' && (p === p.toUpperCase()) !== (color === 'w')) {
                if (canAttack(b, p, r, c, kr, kc)) return true;
            }
        }
    }
    return false;
}

function canAttack(b, piece, fr, fc, tr, tc) {
    const dr = tr - fr;
    const dc = tc - fc;
    const adr = Math.abs(dr);
    const adc = Math.abs(dc);
    const p = piece.toLowerCase();
    if (p === 'p') return adc === 1 && dr === (piece === 'P' ? -1 : 1);
    if (p === 'n') return (adr === 2 && adc === 1) || (adr === 1 && adc === 2);
    if (p === 'k') return adr <= 1 && adc <= 1;
    if (p === 'b') return adr === adc && isPathClearOnBoard(b, fr, fc, tr, tc);
    if (p === 'r') return (dr === 0 || dc === 0) && isPathClearOnBoard(b, fr, fc, tr, tc);
    if (p === 'q') return (adr === adc || dr === 0 || dc === 0) && isPathClearOnBoard(b, fr, fc, tr, tc);
    return false;
}

function isPathClearOnBoard(b, fr, fc, tr, tc) {
    const dr = Math.sign(tr - fr);
    const dc = Math.sign(tc - fc);
    let r = fr + dr;
    let c = fc + dc;
    while (r !== tr || c !== tc) {
        if (b[r][c] !== '.') return false;
        r += dr;
        c += dc;
    }
    return true;
}

function simulateMove(b, fr, fc, tr, tc, promo) {
    const piece = b[fr][fc];
    if (piece.toLowerCase() === 'k' && Math.abs(tc - fc) === 2) {
        const rfc = tc === 6 ? 7 : 0;
        const rtc = tc === 6 ? 5 : 3;
        b[fr][rtc] = b[fr][rfc];
        b[fr][rfc] = '.';
    }
    if (piece.toLowerCase() === 'p' && tc !== fc && b[tr][tc] === '.') {
        b[fr][tc] = '.';
    }
    
    if (promo && piece.toLowerCase() === 'p' && (tr === 0 || tr === 7)) {
        b[tr][tc] = piece === piece.toUpperCase() ? promo.toUpperCase() : promo.toLowerCase();
    } else {
        b[tr][tc] = b[fr][fc];
    }
    b[fr][fc] = '.';
}

function applyMove(moveStr) {
    if (!isValidMove(moveStr)) return false;
    const fromC = moveStr.charCodeAt(0) - 97;
    const fromR = 8 - parseInt(moveStr[1]);
    const toC = moveStr.charCodeAt(2) - 97;
    const toR = 8 - parseInt(moveStr[3]);
    const piece = board[fromR][fromC];
    const target = board[toR][toC];
    const promo = moveStr.length > 4 ? moveStr[4].toLowerCase() : 'q';

    if (piece.toLowerCase() === 'p' || target !== '.') halfMoveClock = 0;
    else halfMoveClock++;

    simulateMove(board, fromR, fromC, toR, toC, promo);

    if (piece === 'K') { castlingRights.wK = false; castlingRights.wQ = false; } // if White King moves, White loses castling rights 
    if (piece === 'k') { castlingRights.bK = false; castlingRights.bQ = false; } // if Black King moves, Black loses castling rights
    if (fromR === 7 && fromC === 0 || toR === 7 && toC === 0) castlingRights.wQ = false; // if Queen's Rook moves or is captured, White loses Q-side castling rights
    if (fromR === 7 && fromC === 7 || toR === 7 && toC === 7) castlingRights.wK = false; // if King's  Rook moves or is captured, White loses K-side castling rights
    if (fromR === 0 && fromC === 0 || toR === 0 && toC === 0) castlingRights.bQ = false; // if Queen's Rook moves or is captured, Black loses Q-side castling rights
    if (fromR === 0 && fromC === 7 || toR === 0 && toC === 7) castlingRights.bK = false; // if King's  Rook moves or is captured, Black loses K-side castling rights

    enPassantTarget = (piece.toLowerCase() === 'p' && Math.abs(toR - fromR) === 2) ? 
        String.fromCharCode(97 + fromC) + (8 - (fromR + toR) / 2) : null;

    if (turn === 'b') fullMoveNumber++;
    turn = turn === 'w' ? 'b' : 'w';
    history.push(getFen().split(" ").slice(0, 4).join(" "));
    return true;
}

function getGameState() {
    const moves = getAllLegalMoves(); // check the number of legal moves
    const inCheck = isKingInCheck(board, turn); // check if King is in check
    if (moves.length === 0) return inCheck ? "CHECKMATE" : "DRAW_STALEMATE"; // if side has no legal moves, it's either checkmate or stalemate
    if (halfMoveClock >= 100) return "DRAW_50_MOVE"; // check draw by 50 moves
    if (isInsufficientMaterial()) return "DRAW_INSUFFICIENT_MATERIAL"; // check draw by insufficient material
    const currentPos = getFen().split(" ").slice(0, 4).join(" ");
    const count = history.filter(h => h === currentPos).length;
    if (count >= 3) return "DRAW_REPETITION"; // check draw by repetition
    return inCheck ? "CHECK" : "NORMAL"; // if it's not checkmate or draw, it's either check or normal state
}

function isInsufficientMaterial() {
    let pieces = [];
    for (let r = 0; r < 8; r++) {
        for (let c = 0; c < 8; c++) {
            if (board[r][c] !== '.') pieces.push(board[r][c].toLowerCase());
        }
    }
    if (pieces.length === 2) return true; // K vs K
    if (pieces.length === 3 && (pieces.includes('b') || pieces.includes('n'))) return true; // K+B vs K or K+N vs K
    return false;
}

function getAllLegalMoves() {
    return getAllLegalMovesFor(board, turn);
}

function getAllLegalMovesFor(b, color) {
    let moves = [];
    const oldBoard = board;
    const oldTurn = turn;
    board = b;
    turn = color;
    for (let r = 0; r < 8; r++) {
        for (let c = 0; c < 8; c++) {
            const p = board[r][c];
            if (p !== '.' && (p === p.toUpperCase() ? 'w' : 'b') === color) {
                for (let tr = 0; tr < 8; tr++) {
                    for (let tc = 0; tc < 8; tc++) {
                        const m = String.fromCharCode(97 + c) + (8 - r) + String.fromCharCode(97 + tc) + (8 - tr);
                        if (isValidMove(m)) moves.push(m);
                    }
                }
            }
        }
    }
    board = oldBoard;
    turn = oldTurn;
    return moves;
}
