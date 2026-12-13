package none.polychess;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeType;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.stage.Stage;
import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.Source;
import org.graalvm.polyglot.Value;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.io.File;
import java.io.InputStreamReader;
import java.util.*;

/**
 * PolyChess - A professional JavaFX Chess application with JS validation and Python AI.
 */
public class PolyChess extends Application {

    private static final int BOARD_SIZE = 8;
    private static final int TILE_SIZE = 80;
    
    // Standard Chess Colors
    private static final Color COLOR_LIGHT = Color.web("#F0D9B5");
    private static final Color COLOR_DARK = Color.web("#B58863");

    private Context polyglot;
    private Value jsEngine;
    private Value pythonAI;

    private StackPane mainStack;
    private VBox startScreen;
    private GridPane boardGrid;
    private StackPane[][] squares = new StackPane[BOARD_SIZE][BOARD_SIZE];
    private Label[] rankLabels = new Label[BOARD_SIZE];
    private Label[] fileLabels = new Label[BOARD_SIZE];
    private TextFlow logFlow;
    private ScrollPane logScrollPane;
    private Label statusLabel;
    private ComboBox<String> colorPicker;
    
    private String selectedSquare = null;
    private boolean isPlayerTurn = true;
    private String playerColor = "w";
    private int moveCount = 1;
    private String lastMove = null;
    private boolean isGameOver = true;

    private final Map<String, Image> pieceImages = new HashMap<>();
    private static final String PIECES_DIR = "pieces/";
    private static final Map<String, String> PIECE_IMAGE_PATHS = Map.ofEntries(
        Map.entry("wP", "Chess_plt45.svg.png"),
        Map.entry("wR", "Chess_rlt45.svg.png"),
        Map.entry("wN", "Chess_nlt45.svg.png"),
        Map.entry("wB", "Chess_blt45.svg.png"),
        Map.entry("wQ", "Chess_qlt45.svg.png"),
        Map.entry("wK", "Chess_klt45.svg.png"),
        Map.entry("bP", "Chess_pdt45.svg.png"),
        Map.entry("bR", "Chess_rdt45.svg.png"),
        Map.entry("bN", "Chess_ndt45.svg.png"),
        Map.entry("bB", "Chess_bdt45.svg.png"),
        Map.entry("bQ", "Chess_qdt45.svg.png"),
        Map.entry("bK", "Chess_kdt45.svg.png")
    );

    @Override
    public void start(Stage primaryStage) {
        initPolyglot();
        
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(10));
        root.setStyle("-fx-background-color: #2c3e50;");

        // Toolbar
        HBox toolbar = new HBox(15);
        toolbar.setPadding(new Insets(0, 0, 15, 0));
        toolbar.setAlignment(Pos.CENTER_LEFT);
        
        Button newGameBtn = new Button("New Game");
        newGameBtn.setStyle("-fx-base: #27ae60; -fx-text-fill: white; -fx-font-weight: bold;");
        newGameBtn.setOnAction(e -> startNewGame());
        
        colorPicker = new ComboBox<>();
        colorPicker.getItems().addAll("Play as White", "Play as Black");
        colorPicker.getSelectionModel().select(0);
        
        statusLabel = new Label("Press 'New Game' to begin!");
        statusLabel.setTextFill(Color.GOLD);
        statusLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 16px;");
        
        toolbar.getChildren().addAll(newGameBtn, colorPicker, statusLabel);
        root.setTop(toolbar);

        // Chessboard with Coordinates
        boardGrid = new GridPane();
        boardGrid.setAlignment(Pos.CENTER);
        boardGrid.setHgap(0);
        boardGrid.setVgap(0);
        boardGrid.setStyle("-fx-border-color: #34495e; -fx-border-width: 5; -fx-background-color: #34495e;");
        
        for (int row = 0; row < BOARD_SIZE; row++) {
            // Rank labels (8-1)
            Label rankLabel = new Label();
            rankLabel.setTextFill(Color.WHITE);
            rankLabel.setPadding(new Insets(0, 5, 0, 0));
            rankLabels[row] = rankLabel;
            boardGrid.add(rankLabel, 0, row + 1);

            for (int col = 0; col < BOARD_SIZE; col++) {
                StackPane square = createSquare(row, col);
                squares[row][col] = square;
                boardGrid.add(square, col + 1, row + 1);
            }
        }
        
        // File labels (a-h)
        for (int col = 0; col < BOARD_SIZE; col++) {
            Label fileLabel = new Label();
            fileLabel.setTextFill(Color.WHITE);
            fileLabel.setAlignment(Pos.CENTER);
            fileLabel.setPrefWidth(TILE_SIZE);
            fileLabels[col] = fileLabel;
            boardGrid.add(fileLabel, col + 1, BOARD_SIZE + 1);
        }

        root.setCenter(boardGrid);

        // Side Panel (Log)
        VBox sidePanel = new VBox(10);
        sidePanel.setPrefWidth(320);
        sidePanel.setPadding(new Insets(10));
        sidePanel.setStyle("-fx-background-color: #34495e; -fx-border-color: #7f8c8d; -fx-border-width: 0 0 0 2;");

        Label logTitle = new Label("MOVE LOG");
        logTitle.setTextFill(Color.WHITE);
        logTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 18px;");

        logFlow = new TextFlow();
        logFlow.setPadding(new Insets(10));
        logFlow.setStyle("-fx-background-color: #2c3e50;");
        
        logScrollPane = new ScrollPane(logFlow);
        logScrollPane.setFitToWidth(true);
        logScrollPane.setPrefHeight(600);
        logScrollPane.setStyle("-fx-background: #2c3e50; -fx-border-color: #7f8c8d;");
        logScrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.ALWAYS);

        sidePanel.getChildren().addAll(logTitle, logScrollPane);
        root.setRight(sidePanel);

        mainStack = new StackPane(root);
        Scene scene = new Scene(mainStack, 1200, 850);
        primaryStage.setTitle("PolyChess - GraalVM Edition");
        primaryStage.setScene(scene);
        primaryStage.show();

        preloadImages();
        
        startScreen = createStartScreen();
        mainStack.getChildren().add(startScreen);
        
        updateBoard();
    }

    private VBox createStartScreen() {
        VBox overlay = new VBox(40);
        overlay.setAlignment(Pos.CENTER);
        overlay.setStyle("-fx-background-color: rgba(44, 62, 80, 0.95);");

        Label title = new Label("WELCOME TO POLYCHESS");
        title.setTextFill(Color.GOLD);
        title.setFont(Font.font("Verdana", FontWeight.BOLD, 40));
        
        Label subtitle = new Label("Choose your side to begin");
        subtitle.setTextFill(Color.WHITE);
        subtitle.setFont(Font.font("Verdana", FontWeight.NORMAL, 20));

        HBox options = new HBox(60);
        options.setAlignment(Pos.CENTER);

        VBox whiteOption = createSideOption("wK", "Play as White", Color.WHITE);
        whiteOption.setOnMouseClicked(e -> {
            playerColor = "w";
            startGameFromOverlay();
        });

        VBox blackOption = createSideOption("bK", "Play as Black", Color.LIGHTGRAY);
        blackOption.setOnMouseClicked(e -> {
            playerColor = "b";
            startGameFromOverlay();
        });

        options.getChildren().addAll(whiteOption, blackOption);
        overlay.getChildren().addAll(title, subtitle, options);
        
        return overlay;
    }

    private VBox createSideOption(String pieceKey, String text, Color textColor) {
        VBox box = new VBox(20);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(30));
        box.setStyle("-fx-background-color: #34495e; -fx-background-radius: 20; -fx-border-color: #7f8c8d; -fx-border-width: 2; -fx-border-radius: 20; -fx-cursor: hand;");
        
        box.setOnMouseEntered(e -> box.setStyle("-fx-background-color: #3e5871; -fx-background-radius: 20; -fx-border-color: GOLD; -fx-border-width: 2; -fx-border-radius: 20; -fx-cursor: hand;"));
        box.setOnMouseExited(e -> box.setStyle("-fx-background-color: #34495e; -fx-background-radius: 20; -fx-border-color: #7f8c8d; -fx-border-width: 2; -fx-border-radius: 20; -fx-cursor: hand;"));

        Image img = pieceImages.get(pieceKey);
        ImageView iv = new ImageView(img);
        iv.setFitWidth(180);
        iv.setFitHeight(180);
        iv.setPreserveRatio(true);

        Label label = new Label(text);
        label.setTextFill(textColor);
        label.setFont(Font.font("Verdana", FontWeight.BOLD, 24));

        box.getChildren().addAll(iv, label);
        return box;
    }

    private void startGameFromOverlay() {
        colorPicker.getSelectionModel().select(playerColor.equals("w") ? 0 : 1);
        mainStack.getChildren().remove(startScreen);
        startNewGame();
    }

    private void initPolyglot() {
        try {
            polyglot = Context.newBuilder("js", "python")
                    .allowAllAccess(true)
                    .build();

            polyglot.eval(Source.newBuilder("js", 
                    new InputStreamReader(Objects.requireNonNull(getClass().getResourceAsStream("/chessboard.js"))), 
                    "chessboard.js").build());
            jsEngine = polyglot.getBindings("js");

            polyglot.eval(Source.newBuilder("python", 
                    new InputStreamReader(Objects.requireNonNull(getClass().getResourceAsStream("/chess_ai.py"))), 
                    "chess_ai.py").build());
            pythonAI = polyglot.getBindings("python");
            
        } catch (Exception e) {
            System.err.println("Polyglot Init Failed: " + e.getMessage());
        }
    }

    private void preloadImages() {
        File piecesDir = new File(PIECES_DIR);
        log("Loading pieces from: " + piecesDir.getAbsolutePath(), Color.GRAY, true);
        
        PIECE_IMAGE_PATHS.forEach((key, filename) -> {
            try {
                File file = new File(piecesDir, filename);
                if (file.exists()) {
                    Image img = new Image(file.toURI().toString(), false); // Synchronous loading
                    if (img.isError()) {
                        log("Error loading " + key + ": " + img.getException().getMessage(), Color.RED, true);
                    } else {
                        pieceImages.put(key, img);
                    }
                } else {
                    log("Piece not found: " + filename, Color.ORANGE, true);
                }
            } catch (Exception e) {
                log("Failed to load " + key + ": " + e.getMessage(), Color.RED, true);
            }
        });
        
        if (pieceImages.size() == PIECE_IMAGE_PATHS.size()) {
            log("All pieces loaded successfully.", Color.LIGHTGREEN, true);
        } else {
            log("Warning: Only " + pieceImages.size() + "/" + PIECE_IMAGE_PATHS.size() + " pieces loaded.", Color.YELLOW, true);
        }
    }

    private void startNewGame() {
        if (jsEngine == null) return;
        
        // Apply the selected color from the picker
        playerColor = colorPicker.getSelectionModel().getSelectedIndex() == 0 ? "w" : "b";
        
        jsEngine.getMember("resetGame").execute();
        isGameOver = false;
        moveCount = 1;
        lastMove = null;
        selectedSquare = null;
        logFlow.getChildren().clear();
        log("--- NEW GAME ---", Color.GOLD, true);
        updateBoard();
        clearHighlights();
        
        isPlayerTurn = playerColor.equals("w");
        updateStatus();
        
        if (!isPlayerTurn) {
            handleAIMove();
        }
    }

    private StackPane createSquare(int row, int col) {
        StackPane pane = new StackPane();
        pane.setPrefSize(TILE_SIZE, TILE_SIZE);
        Rectangle rect = new Rectangle(TILE_SIZE, TILE_SIZE);
        rect.setFill((row + col) % 2 == 0 ? COLOR_LIGHT : COLOR_DARK);
        rect.setStrokeType(StrokeType.INSIDE);
        pane.getChildren().add(rect);
        pane.setOnMouseClicked(e -> {
            if (isPlayerTurn && !isGameOver) handleSquareClick(row, col);
        });
        return pane;
    }

    private void handleSquareClick(int row, int col) {
        int jr = playerColor.equals("w") ? row : 7 - row;
        int jc = playerColor.equals("w") ? col : 7 - col;
        String coord = formatCoord(jr, jc);
        Value boardState = jsEngine.getMember("getBoardState").execute();
        String pieceAtSquare = boardState.getArrayElement(jr).getArrayElement(jc).asString();

        if (selectedSquare == null) {
            // Only allow selecting own pieces
            if (!pieceAtSquare.isEmpty() && pieceAtSquare.startsWith(playerColor)) {
                selectedSquare = coord;
                highlightSquare(row, col, Color.YELLOW);
            }
        } else {
            String move = selectedSquare + coord;
            if (isValidMove(move)) {
                if (isPromotion(move)) {
                    String promo = showPromotionDialog();
                    move += promo;
                }
                executeMove(move, true);
                selectedSquare = null;
                if (!isGameOver) {
                    isPlayerTurn = false;
                    updateStatus();
                    new Thread(() -> {
                        try { Thread.sleep(800); } catch (InterruptedException ex) {}
                        Platform.runLater(this::handleAIMove);
                    }).start();
                }
            } else {
                // If clicking another own piece, change selection
                if (!pieceAtSquare.isEmpty() && pieceAtSquare.startsWith(playerColor)) {
                    selectedSquare = coord;
                    clearHighlights();
                    highlightSquare(row, col, Color.YELLOW);
                } else {
                    selectedSquare = null;
                    clearHighlights();
                }
            }
        }
    }

    private boolean isPromotion(String move) {
        int fr = 8 - (move.charAt(1) - '0');
        int fc = move.charAt(0) - 'a';
        int tr = 8 - (move.charAt(3) - '0');
        Value boardState = jsEngine.getMember("getBoardState").execute();
        String piece = boardState.getArrayElement(fr).getArrayElement(fc).asString();
        return piece.endsWith("P") && (tr == 0 || tr == 7);
    }

    private String showPromotionDialog() {
        Dialog<String> dialog = new Dialog<>();
        dialog.setTitle("Pawn Promotion");
        dialog.setHeaderText("Choose promotion piece:");
        
        HBox hbox = new HBox(15);
        hbox.setAlignment(Pos.CENTER);
        hbox.setPadding(new Insets(20));
        
        String[] pieces = {"Q", "R", "B", "N"};
        String[] names = {"Queen", "Rook", "Bishop", "Knight"};
        String[] codes = {"q", "r", "b", "n"};
        
        for (int i = 0; i < pieces.length; i++) {
            String p = playerColor + pieces[i];
            Image img = pieceImages.get(p);
            ImageView iv = new ImageView(img);
            iv.setFitWidth(60);
            iv.setFitHeight(60);
            
            Button btn = new Button(null, iv);
            btn.setTooltip(new Tooltip(names[i]));
            final String code = codes[i];
            btn.setOnAction(e -> {
                dialog.setResult(code);
                dialog.close();
            });
            hbox.getChildren().add(btn);
        }
        
        dialog.getDialogPane().setContent(hbox);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CANCEL);
        dialog.getDialogPane().lookupButton(ButtonType.CANCEL).setVisible(false);
        
        Optional<String> result = dialog.showAndWait();
        return result.orElse("q");
    }

    private void handleAIMove() {
        try {
            String aiColor = playerColor.equals("w") ? "b" : "w";
            syncPythonBoard();
            String aiMove = pythonAI.getMember("get_best_move_str").execute(aiColor, jsEngine).asString();
            if (!aiMove.equals("0000")) {
                executeMove(aiMove, false);
            }
        } catch (Exception e) {
            log("AI Error: " + e.getMessage(), Color.RED, true);
        } finally {
            isPlayerTurn = true;
            updateStatus();
        }
    }

    private void syncPythonBoard() {
        Value boardState = jsEngine.getMember("getBoardState").execute();
        pythonAI.getMember("sync_board").execute(boardState, lastMove);
    }

    private boolean isValidMove(String move) {
        return jsEngine.getMember("isValidMove").execute(move).asBoolean();
    }

    private void executeMove(String move, boolean isPlayer) {
        try {
            // Identify move type BEFORE applying
            Value boardBefore = jsEngine.getMember("getBoardState").execute();
            int fr = 8 - (move.charAt(1) - '0');
            int fc = move.charAt(0) - 'a';
            int tr = 8 - (move.charAt(3) - '0');
            int tc = move.charAt(2) - 'a';
            
            String piece = boardBefore.getArrayElement(fr).getArrayElement(fc).asString();
            String target = boardBefore.getArrayElement(tr).getArrayElement(tc).asString();
            
            boolean isCapture = !target.isEmpty() || (piece.endsWith("P") && fc != tc);
            boolean isCastle = piece.endsWith("K") && Math.abs(fc - tc) == 2;
            boolean isPromotion = piece.endsWith("P") && (tr == 0 || tr == 7);

            // Get SAN before applying move
            String san = jsEngine.getMember("toAlgebraic").execute(move).asString();
            
            jsEngine.getMember("applyMove").execute(move);
            lastMove = move;
            updateBoard();
            highlightMove(move);
            
            // Determine resulting state
            String state = jsEngine.getMember("getGameState").execute().asString();
            boolean isCheckmate = state.equals("CHECKMATE");
            boolean isCheck = state.equals("CHECK");
            boolean isDraw = state.startsWith("DRAW");
            //boolean isDraw = isDraw(state);

            // Sound Logic - Build Sequence
            List<String> soundsToPlay = new ArrayList<>();
            
            if (isCapture) {
                soundsToPlay.add("capture.wav");
            } else if (isCastle) {
                soundsToPlay.add("castle.wav");
            }
            
            if (isPromotion) {
                soundsToPlay.add("promote.wav");
            }
            
            if (isCheckmate) {
                soundsToPlay.add("checkmate.wav");
            } else if (isCheck) {
                soundsToPlay.add("check.wav");
            } else if (isDraw) {
                soundsToPlay.add("draw.wav");
            }
            
            if (soundsToPlay.isEmpty()) {
                soundsToPlay.add("move.wav");
            }
            
            playSounds(soundsToPlay);

            boolean isWhiteMove = (isPlayer && playerColor.equals("w") || !isPlayer && playerColor.equals("b"));
            String paddedSan = String.format("%-8s", san);
            if (isWhiteMove) {
                log(String.format("%2d. %s", moveCount, paddedSan), isPlayer ? Color.WHITE : Color.GOLD, false);
            } else {
                log(paddedSan, isPlayer ? Color.WHITE : Color.GOLD, true);
                moveCount++;
            }
            
            checkGameState(state);
        } catch (Exception e) {
            log("Move Error: " + e.getMessage(), Color.RED, true);
        }
    }

    private void checkGameState(String state) {
        if (state.equals("CHECKMATE")) {
            isGameOver = true;
            statusLabel.setText("CHECKMATE! " + (isPlayerTurn ? "You win" : "AI wins"));
            
            boolean isWhiteWin = (isPlayerTurn && playerColor.equals("w")) || (!isPlayerTurn && playerColor.equals("b"));
            log(isWhiteWin ? "1-0" : "0-1", Color.RED, true);
        } else if (state.startsWith("DRAW")) {
            isGameOver = true;
            String reason = state.replace("DRAW_", "").replace("_", " ");
            statusLabel.setText("DRAW: " + reason);
            log("1/2-1/2", Color.GRAY, true);
        } else if (state.equals("CHECK")) {
            statusLabel.setText("CHECK!");
        } else {
            updateStatus();
        }
    }

    private void updateStatus() {
        if (!isGameOver) {
            statusLabel.setText(isPlayerTurn ? "Your Turn (" + (playerColor.equals("w") ? "White" : "Black") + ")" : "AI Thinking...");
        }
    }

    private void updateBoard() {
        Value board = jsEngine.getMember("getBoardState").execute();
        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                int jr = playerColor.equals("w") ? r : 7 - r;
                int jc = playerColor.equals("w") ? c : 7 - c;
                updateSquarePiece(r, c, board.getArrayElement(jr).getArrayElement(jc).asString());
            }
        }
        updateLabels();
        Platform.runLater(() -> boardGrid.requestLayout());
    }

    private void updateLabels() {
        for (int i = 0; i < BOARD_SIZE; i++) {
            rankLabels[i].setText(String.valueOf(playerColor.equals("w") ? 8 - i : i + 1));
            fileLabels[i].setText(String.valueOf((char)(playerColor.equals("w") ? 'a' + i : 'h' - i)));
        }
    }

    private void updateSquarePiece(int row, int col, String piece) {
        StackPane pane = squares[row][col];
        pane.getChildren().removeIf(node -> node instanceof ImageView);
        if (piece != null && !piece.isEmpty()) {
            Image img = pieceImages.get(piece);
            if (img != null) {
                ImageView iv = new ImageView(img);
                iv.setFitWidth(TILE_SIZE * 0.85);
                iv.setFitHeight(TILE_SIZE * 0.85);
                iv.setPreserveRatio(true);
                iv.setSmooth(true);
                iv.setCache(true);
                iv.setMouseTransparent(true);
                pane.getChildren().add(iv);
                StackPane.setAlignment(iv, Pos.CENTER);
            }
        }
    }

    private String formatCoord(int jr, int jc) {
        return "" + (char)('a' + jc) + (8 - jr);
    }

    private void highlightSquare(int row, int col, Color color) {
        Rectangle rect = (Rectangle) squares[row][col].getChildren().get(0);
        if (color == null) {
            rect.setStroke(null);
            rect.setStrokeWidth(0);
        } else {
            rect.setStroke(color);
            rect.setStrokeWidth(4);
        }
    }

    private void highlightMove(String move) {
        clearHighlights();
        int fjr = 8 - (move.charAt(1) - '0');
        int fjc = move.charAt(0) - 'a';
        int tjr = 8 - (move.charAt(3) - '0');
        int tjc = move.charAt(2) - 'a';
        
        int fr = playerColor.equals("w") ? fjr : 7 - fjr;
        int fc = playerColor.equals("w") ? fjc : 7 - fjc;
        int tr = playerColor.equals("w") ? tjr : 7 - tjr;
        int tc = playerColor.equals("w") ? tjc : 7 - tjc;
        
        highlightSquare(fr, fc, Color.web("#3498db", 0.5));
        highlightSquare(tr, tc, Color.web("#2ecc71", 0.5));
    }

    private void clearHighlights() {
        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                highlightSquare(r, c, null);
            }
        }
    }

    private void playSounds(List<String> names) {
        if (names.isEmpty()) return;
        new Thread(() -> {
            for (String name : names) {
                try {
                    File soundFile = new File("sounds/" + name);
                    if (soundFile.exists()) {
                        AudioInputStream audioIn = AudioSystem.getAudioInputStream(soundFile);
                        Clip clip = AudioSystem.getClip();
                        clip.open(audioIn);
                        clip.start();
                        // Wait for clip to finish + small gap
                        Thread.sleep(clip.getMicrosecondLength() / 1000 + 100);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }).start();
    }

    private void log(String msg, Color color, boolean newline) {
        Platform.runLater(() -> {
            Text text = new Text(msg);
            text.setFill(color);
            text.setFont(Font.font("Consolas", FontWeight.BOLD, 16));
            logFlow.getChildren().add(text);
            if (newline) {
                logFlow.getChildren().add(new Text("\n"));
            }
            logScrollPane.setVvalue(1.0);
        });
    }

    public static void main(String[] args) {
        launch(args);
    }
}
