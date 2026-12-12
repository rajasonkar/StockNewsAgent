package com.stocknews;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.awt.Desktop;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

public class StockNewsApp extends Application {
    private final ObservableList<StockSignal> signals = FXCollections.observableArrayList();
    private final ObservableList<AnalysisRow> analysisRows = FXCollections.observableArrayList();
    private final NewsAgent agent = new NewsAgent();
    private final Label status = new Label("Ready");
    private final List<StockSignal> allSignals = new ArrayList<>();
    private Timeline autoRefresh;

    private ComboBox<String> sourceFilterField;
    private TextField searchFilterField;
    private ComboBox<String> sentimentFilterField;
    private Spinner<Integer> minScoreFilterField;

    @Override
    public void start(Stage stage) {
        TableView<StockSignal> newsTable = createNewsTable();
        TableView<AnalysisRow> analysisTable = createAnalysisTable();

        Tab newsTab = new Tab("News", newsTable);
        newsTab.setClosable(false);
        Tab analysisTab = new Tab("Analysis", analysisTable);
        analysisTab.setClosable(false);
        TabPane tabPane = new TabPane(newsTab, analysisTab);

        Button refresh = new Button("Refresh latest news");
        refresh.setOnAction(e -> refreshNews(newsTable, refresh));
        Button openNews = new Button("Open selected news");
        openNews.setOnAction(e -> openSelected(newsTable.getSelectionModel().getSelectedItem()));
        Button download = new Button("Download Report");
        download.setOnAction(e -> downloadReport(stage));
        Button help = new Button("Help");
        help.setOnAction(e -> showHelp());
        Button pnl = new Button("Profit / Loss");
        pnl.setOnAction(e -> showPnlCalculator(newsTable));

        Label disclaimer = new Label("Research tool only — estimates are not investment advice. Verify live prices before trading.");
        disclaimer.setStyle("-fx-text-fill: #a33;");

        HBox controls = new HBox(10, refresh, openNews, pnl, download, help);
        controls.setStyle("-fx-background-color: white;");

        TextField search = new TextField();
        search.setPromptText("Company or symbol");
        search.setPrefWidth(180);

        ComboBox<String> sourceFilter = new ComboBox<>();
        sourceFilter.getItems().add("All Sources");
        sourceFilter.setValue("All Sources");
        sourceFilter.setPrefWidth(160);

        sourceFilterField = sourceFilter;

        ComboBox<String> sentimentFilter = new ComboBox<>();
        sentimentFilter.getItems().addAll("All Sentiments", "Positive", "Neutral", "Negative");
        sentimentFilter.setValue("All Sentiments");
        sentimentFilter.setPrefWidth(130);

        Spinner<Integer> minScore = new Spinner<>(-100, 100, 0, 5);
        minScore.setEditable(true);
        minScore.setPrefWidth(85);

        searchFilterField = search;
        sentimentFilterField = sentimentFilter;
        minScoreFilterField = minScore;

        Runnable applyFilters = () -> applySignalFilters(search.getText(), sourceFilter.getValue(),
            sentimentFilter.getValue(), minScore.getValue());
        search.textProperty().addListener((observable, oldValue, newValue) -> applyFilters.run());
        sourceFilter.valueProperty().addListener((observable, oldValue, newValue) -> applyFilters.run());
        sentimentFilter.valueProperty().addListener((observable, oldValue, newValue) -> applyFilters.run());
        minScore.valueProperty().addListener((observable, oldValue, newValue) -> applyFilters.run());

        HBox filterRow = new HBox(10,
            new Label("Search:"), search,
            new Label("Source:"), sourceFilter,
            new Label("Sentiment:"), sentimentFilter,
            new Label("Minimum Score:"), minScore);
        filterRow.setStyle("-fx-background-color: white;");

        Canvas candleCanvas = new Canvas(2200, 520);
        candleCanvas.setStyle("-fx-background-color: white;");

        ComboBox<String> chartPeriod = new ComboBox<>();
        chartPeriod.getItems().addAll("Daily", "Monthly");
        chartPeriod.setValue("Daily");

        HBox chartControls = new HBox(10, new Label("Chart View:"), chartPeriod);
        Label technicalLabel = new Label("Select a stock to show candlesticks, RSI and moving averages.");
        technicalLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");

        newsTable.getSelectionModel().selectedItemProperty().addListener((observable, oldItem, item) -> {
            if (item != null) updateCandlestickChart(item, candleCanvas, technicalLabel, chartPeriod.getValue());
        });
        chartPeriod.valueProperty().addListener((observable, oldValue, newValue) -> {
            StockSignal item = newsTable.getSelectionModel().getSelectedItem();
            if (item != null) updateCandlestickChart(item, candleCanvas, technicalLabel, newValue);
        });

        ScrollPane chartScroller = new ScrollPane(candleCanvas);
        chartScroller.setPrefHeight(540);
        chartScroller.setFitToHeight(false);
        chartScroller.setFitToWidth(false);
        chartScroller.setPannable(true);
        chartScroller.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        chartScroller.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        chartScroller.setStyle("-fx-background-color: white; -fx-background: white;");

        VBox chartContent = new VBox(10, chartControls, technicalLabel, chartScroller);
        chartContent.setPadding(new Insets(10));
        chartContent.setStyle("-fx-background-color: white;");
        Tab chartTab = new Tab("Charts", chartContent);
        chartTab.setClosable(false);
        tabPane.getTabs().add(chartTab);

        BorderPane content = new BorderPane(tabPane);
        content.setStyle("-fx-background-color: white;");
        VBox top = new VBox(8, controls, filterRow, status, disclaimer);
        top.setStyle("-fx-background-color: white;");
        top.setPadding(new Insets(10));
        content.setTop(top);
        content.setPadding(new Insets(0, 10, 10, 10));

        Scene scene = new Scene(content, 1320, 620);
        scene.getStylesheets().add(getClass().getResource("/stock-news.css").toExternalForm());
        scene.getRoot().setStyle("-fx-base: white; -fx-background-color: white;"
            + " -fx-control-inner-background: white; -fx-focus-color: transparent;");

        stage.setTitle("Indian Stock News Agent");
        stage.setScene(scene);
        stage.setMaximized(true);
        stage.show();
        refresh.fire();

        autoRefresh = new Timeline(new KeyFrame(Duration.minutes(5), event -> refreshNews(newsTable, refresh)));
        autoRefresh.setCycleCount(Timeline.INDEFINITE);
        autoRefresh.play();
    }

    private TableView<StockSignal> createNewsTable() {
        TableView<StockSignal> table = new TableView<>(signals);
        table.setStyle("-fx-background-color: white;");

        TableColumn<StockSignal, Integer> serial = new TableColumn<>("S. No.");
        serial.setPrefWidth(55);
        serial.setCellValueFactory(new PropertyValueFactory<>("serial"));

        TableColumn<StockSignal, String> symbol = new TableColumn<>("Symbol");
        symbol.setPrefWidth(90);
        symbol.setCellValueFactory(new PropertyValueFactory<>("symbol"));

        TableColumn<StockSignal, String> company = new TableColumn<>("Company");
        company.setPrefWidth(155);
        company.setCellValueFactory(new PropertyValueFactory<>("company"));

        TableColumn<StockSignal, String> newsDate = new TableColumn<>("News Date");
        newsDate.setPrefWidth(145);
        newsDate.setCellValueFactory(new PropertyValueFactory<>("newsDate"));

        TableColumn<StockSignal, Integer> score = new TableColumn<>("Score");
        score.setPrefWidth(65);
        score.setCellValueFactory(new PropertyValueFactory<>("score"));

        TableColumn<StockSignal, String> sentiment = new TableColumn<>("Sentiment");
        sentiment.setPrefWidth(85);
        sentiment.setCellValueFactory(new PropertyValueFactory<>("sentiment"));

        TableColumn<StockSignal, Double> current = priceColumn("Current Price", "currentPrice", 110);
        TableColumn<StockSignal, Double> entry = priceColumn("Entry Price", "entryPrice", 110);
        TableColumn<StockSignal, Double> target = priceColumn("Target Price (TP)", "targetPrice", 120);
        TableColumn<StockSignal, Double> stop = priceColumn("Stop Loss (SL)", "stopLoss", 110);

        TableColumn<StockSignal, Double> riskReward = new TableColumn<>("Risk : Reward");
        riskReward.setPrefWidth(110);
        riskReward.setCellValueFactory(new PropertyValueFactory<>("riskRewardRatio"));
        riskReward.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Double value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null || value == 0 ? "N/A" : "1 : " + String.format("%.2f", value));
            }
        });

        TableColumn<StockSignal, Integer> holdDays = new TableColumn<>("Hold (Days)");
        holdDays.setPrefWidth(90);
        holdDays.setCellValueFactory(new PropertyValueFactory<>("holdDays"));

        TableColumn<StockSignal, String> headline = new TableColumn<>("Latest headline");
        headline.setPrefWidth(260);
        headline.setCellValueFactory(new PropertyValueFactory<>("headline"));

        TableColumn<StockSignal, String> source = new TableColumn<>("Source");
        source.setPrefWidth(100);
        source.setCellValueFactory(new PropertyValueFactory<>("source"));

        table.getColumns().addAll(List.of(serial, symbol, company, newsDate, score, sentiment,
            current, entry, target, stop, riskReward, holdDays, headline, source));

        table.setRowFactory(tv -> {
            TableRow<StockSignal> row = new TableRow<>() {
                private boolean listenerAdded;

                private void applyRowStyle() {
                    StockSignal item = getItem();
                    if (item == null || isEmpty()) {
                        setStyle("-fx-background-color: white;");
                        return;
                    }
                    if (isSelected()) {
                        setStyle("-fx-background-color: #1f4e78; -fx-text-fill: white;"
                            + " -fx-text-background-color: white; -fx-font-weight: bold;");
                        return;
                    }

                    Set<String> itemSources = new HashSet<>();
                    int companyCount = 0;
                    for (StockSignal signal : signals) {
                        if (signal.getSymbol().equals(item.getSymbol())) {
                            companyCount++;
                            if (signal.getSource() != null) itemSources.add(signal.getSource());
                        }
                    }
                    Set<String> allSources = new HashSet<>();
                    for (StockSignal signal : signals) {
                        if (signal.getSymbol().equals(item.getSymbol()) && signal.getSource() != null) {
                            allSources.add(signal.getSource());
                        }
                    }

                    if (allSources.size() > 1) {
                        setStyle("-fx-background-color: #fff0b3; -fx-text-fill: #111111;"
                            + " -fx-text-background-color: #111111; -fx-font-weight: bold;");
                    } else if (companyCount > 1) {
                        setStyle("-fx-background-color: white; -fx-text-fill: #111111;"
                            + " -fx-text-background-color: #111111; -fx-font-weight: bold;");
                    } else {
                        setStyle("-fx-background-color: white; -fx-text-fill: #111111;"
                            + " -fx-text-background-color: #111111;");
                    }
                }

                @Override
                protected void updateItem(StockSignal item, boolean empty) {
                    super.updateItem(item, empty);
                    if (!listenerAdded) {
                        listenerAdded = true;
                        selectedProperty().addListener((observable, oldValue, newValue) -> applyRowStyle());
                    }
                    applyRowStyle();
                }
            };
            return row;
        });
        table.setPrefWidth(1800);
        table.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        return table;
    }

    private TableView<AnalysisRow> createAnalysisTable() {
        TableView<AnalysisRow> table = new TableView<>(analysisRows);
        table.setStyle("-fx-background-color: white;");

        TableColumn<AnalysisRow, String> symbol = new TableColumn<>("Symbol");
        symbol.setPrefWidth(100);
        symbol.setCellValueFactory(new PropertyValueFactory<>("symbol"));

        TableColumn<AnalysisRow, String> company = new TableColumn<>("Company");
        company.setPrefWidth(180);
        company.setCellValueFactory(new PropertyValueFactory<>("company"));

        TableColumn<AnalysisRow, Integer> mentions = new TableColumn<>("News Mentions");
        mentions.setPrefWidth(110);
        mentions.setCellValueFactory(new PropertyValueFactory<>("mentions"));

        TableColumn<AnalysisRow, Integer> sources = new TableColumn<>("Sources");
        sources.setPrefWidth(80);
        sources.setCellValueFactory(new PropertyValueFactory<>("sourceCount"));

        TableColumn<AnalysisRow, String> sourceNames = new TableColumn<>("Source Names");
        sourceNames.setPrefWidth(220);
        sourceNames.setCellValueFactory(new PropertyValueFactory<>("sourceNames"));

        TableColumn<AnalysisRow, Integer> positive = new TableColumn<>("Positive");
        positive.setPrefWidth(80);
        positive.setCellValueFactory(new PropertyValueFactory<>("positiveCount"));

        TableColumn<AnalysisRow, Integer> negative = new TableColumn<>("Negative");
        negative.setPrefWidth(80);
        negative.setCellValueFactory(new PropertyValueFactory<>("negativeCount"));

        TableColumn<AnalysisRow, Integer> neutral = new TableColumn<>("Neutral");
        neutral.setPrefWidth(80);
        neutral.setCellValueFactory(new PropertyValueFactory<>("neutralCount"));

        TableColumn<AnalysisRow, Integer> bestScore = new TableColumn<>("Best Score");
        bestScore.setPrefWidth(90);
        bestScore.setCellValueFactory(new PropertyValueFactory<>("bestScore"));

        TableColumn<AnalysisRow, Double> avgRR = new TableColumn<>("Avg Risk:Reward");
        avgRR.setPrefWidth(120);
        avgRR.setCellValueFactory(new PropertyValueFactory<>("averageRiskReward"));
        avgRR.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Double value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null || value == 0 ? "N/A" : "1 : " + String.format("%.2f", value));
            }
        });

        TableColumn<AnalysisRow, Double> rsi = new TableColumn<>("RSI (14)");
        rsi.setPrefWidth(90);
        rsi.setCellValueFactory(cell -> {
            StockSignal signal = findAnalysisSignal(cell.getTableView(), cell.getValue().getSymbol());
            if (signal == null) return new javafx.beans.property.SimpleObjectProperty<>(0.0);
            return new javafx.beans.property.SimpleObjectProperty<>(signal.getRsi());
        });

        TableColumn<AnalysisRow, Double> sma50 = new TableColumn<>("SMA 50");
        sma50.setPrefWidth(110);
        sma50.setCellValueFactory(cell -> {
            StockSignal signal = findAnalysisSignal(cell.getTableView(), cell.getValue().getSymbol());
            if (signal == null) return new javafx.beans.property.SimpleObjectProperty<>(0.0);
            return new javafx.beans.property.SimpleObjectProperty<>(signal.getSma50());
        });

        TableColumn<AnalysisRow, Double> sma200 = new TableColumn<>("SMA 200");
        sma200.setPrefWidth(110);
        sma200.setCellValueFactory(cell -> {
            StockSignal signal = findAnalysisSignal(cell.getTableView(), cell.getValue().getSymbol());
            if (signal == null) return new javafx.beans.property.SimpleObjectProperty<>(0.0);
            return new javafx.beans.property.SimpleObjectProperty<>(signal.getSma200());
        });

        table.getColumns().addAll(List.of(symbol, company, mentions, sources, sourceNames,
            positive, negative, neutral, bestScore, avgRR, rsi, sma50, sma200));
        table.setPrefWidth(1500);
        table.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        return table;
    }

    private TableColumn<StockSignal, Double> priceColumn(String title, String property, int width) {
        TableColumn<StockSignal, Double> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setCellValueFactory(new PropertyValueFactory<>(property));
        column.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Double value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null || value == 0 ? "N/A" : String.format("₹%.2f", value));
            }
        });
        return column;
    }

    private void refreshNews(TableView<StockSignal> table, Button refresh) {
        refresh.setDisable(true);
        status.setText("Fetching news and live prices...");
        Task<List<StockSignal>> task = new Task<>() {
            @Override
            protected List<StockSignal> call() throws Exception {
                return agent.analyzeLatestNews();
            }
        };
        task.setOnSucceeded(e -> {
            Map<String, StockSignal> previous = new HashMap<>();
            for (StockSignal signal : signals) previous.put(signal.getSymbol(), signal);
            List<StockSignal> refreshed = task.getValue();
            for (StockSignal signal : refreshed) {
                StockSignal old = previous.get(signal.getSymbol());
                if (old != null && old.getQuantity() > 0 && old.getEntryPrice() > 0) {
                    if (old.isPnlCalculated()) {
                        signal.setPnlCalculated(true);
                        signal.setEntryPrice(old.getEntryPrice());
                        signal.setExitPrice(old.getExitPrice());
                        signal.setQuantity(old.getQuantity());
                        calculatePnl(signal);
                    }
                }
            }
            signals.setAll(refreshed);
            updateAnalysis(refreshed);
            allSignals.clear();
            allSignals.addAll(refreshed);
            updateSourceFilterOptions(refreshed);
            applySignalFilters(
                searchFilterField == null ? "" : searchFilterField.getText(),
                sourceFilterField == null ? "All Sources" : sourceFilterField.getValue(),
                sentimentFilterField == null ? "All Sentiments" : sentimentFilterField.getValue(),
                minScoreFilterField == null ? 0 : minScoreFilterField.getValue());

            status.setText("Updated: " + DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm").format(java.time.LocalDateTime.now()));
            refresh.setDisable(false);
        });
        task.setOnFailed(e -> {
            status.setText("Error: " + task.getException().getMessage());
            refresh.setDisable(false);
        });
        Thread thread = new Thread(task, "news-refresh");
        thread.setDaemon(true);
        thread.start();
    }

    private void applySignalFilters(String searchText, String sourceName,
                                    String sentimentName, int minScore) {
        String query = searchText == null ? "" : searchText.toLowerCase(Locale.ROOT).trim();
        List<StockSignal> filtered = new ArrayList<>();
        for (StockSignal signal : allSignals) {
            boolean matchesSearch = query.isEmpty()
                || signal.getSymbol().toLowerCase(Locale.ROOT).contains(query)
                || signal.getCompany().toLowerCase(Locale.ROOT).contains(query);
            boolean matchesSource = "All Sources".equals(sourceName)
                || Objects.equals(sourceName, signal.getSource());
            boolean matchesSentiment = "All Sentiments".equals(sentimentName)
                || Objects.equals(sentimentName, signal.getSentiment());
            boolean matchesScore = signal.getScore() >= minScore;
            if (matchesSearch && matchesSource && matchesSentiment && matchesScore) filtered.add(signal);
        }
        signals.setAll(filtered);
        status.setText(filtered.size() + " of " + allSignals.size() + " news recommendations shown");
    }

    private void updateSourceFilterOptions(List<StockSignal> refreshed) {
        if (sourceFilterField == null) return;
        String selected = sourceFilterField.getValue();
        SortedSet<String> sources = new TreeSet<>();
        sources.add("All Sources");
        for (StockSignal signal : refreshed) {
            if (signal.getSource() != null && !signal.getSource().isBlank()) sources.add(signal.getSource());
        }
        sourceFilterField.getItems().setAll(sources);
        sourceFilterField.setValue(sources.contains(selected) ? selected : "All Sources");
    }

    private void updateAnalysis(List<StockSignal> signalList) {
        Map<String, AnalysisRow> grouped = new LinkedHashMap<>();
        for (StockSignal signal : signalList) {
            AnalysisRow row = grouped.computeIfAbsent(signal.getSymbol(),
                symbol -> new AnalysisRow(symbol, signal.getCompany()));
            row.add(signal);
        }
        List<AnalysisRow> sorted = new ArrayList<>(grouped.values());
        sorted.sort(Comparator.comparingInt(AnalysisRow::getMentions).reversed()
            .thenComparing(AnalysisRow::getBestScore).reversed()
            .thenComparing(AnalysisRow::getSymbol));
        analysisRows.setAll(sorted);
    }

    private StockSignal findAnalysisSignal(TableView<AnalysisRow> table, String symbol) {
        for (StockSignal signal : allSignals) {
            if (signal.getSymbol().equals(symbol)) return signal;
        }
        return null;
    }

    private void updateCandlestickChart(StockSignal signal, Canvas canvas, Label label, String period) {
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.clearRect(0, 0, canvas.getWidth(), canvas.getHeight());
        gc.setFill(Color.WHITE);
        gc.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());

        List<NewsAgent.CandlestickPoint> candles = "Monthly".equals(period)
            ? agent.getMonthlyCandles(signal.getSymbol())
            : agent.getCandlestickHistory(signal.getSymbol());
        if (candles.isEmpty()) {
            label.setText("No candlestick price history is available for " + signal.getSymbol());
            return;
        }

        double width = canvas.getWidth();
        double height = canvas.getHeight();
        double left = 55;
        double right = 20;
        double top = 20;
        double bottom = 45;
        double plotWidth = width - left - right;
        double plotHeight = height - top - bottom;

        double minPrice = Double.MAX_VALUE;
        double maxPrice = -Double.MAX_VALUE;
        for (NewsAgent.CandlestickPoint candle : candles) {
            minPrice = Math.min(minPrice, candle.low());
            maxPrice = Math.max(maxPrice, candle.high());
        }
        if (maxPrice == minPrice) maxPrice += 1;

        double priceRange = maxPrice - minPrice;
        double candleWidth = Math.max(3, Math.min(18, plotWidth / candles.size() * 0.65));

        gc.setStroke(Color.LIGHTGRAY);
        gc.setLineWidth(1);
        for (int i = 0; i <= 5; i++) {
            double y = top + plotHeight * i / 5.0;
            gc.strokeLine(left, y, width - right, y);
            double price = maxPrice - priceRange * i / 5.0;
            gc.setFill(Color.DARKSLATEGRAY);
            gc.fillText(String.format(Locale.US, "₹%.2f", price), 2, y + 4);
        }

        for (int i = 0; i < candles.size(); i++) {
            NewsAgent.CandlestickPoint candle = candles.get(i);
            double x = left + plotWidth * (i + 0.5) / candles.size();
            double openY = top + (maxPrice - candle.open()) / priceRange * plotHeight;
            double closeY = top + (maxPrice - candle.close()) / priceRange * plotHeight;
            double highY = top + (maxPrice - candle.high()) / priceRange * plotHeight;
            double lowY = top + (maxPrice - candle.low()) / priceRange * plotHeight;

            boolean positive = candle.close() >= candle.open();
            gc.setStroke(positive ? Color.GREEN : Color.RED);
            gc.setFill(positive ? Color.GREEN : Color.RED);
            gc.strokeLine(x, highY, x, lowY);
            double bodyTop = Math.min(openY, closeY);
            double bodyHeight = Math.max(2, Math.abs(closeY - openY));
            gc.fillRect(x - candleWidth / 2, bodyTop, candleWidth, bodyHeight);

            int labelInterval = "Monthly".equals(period)
                ? 1
                : Math.max(1, candles.size() / 10);
            if (i % labelInterval == 0 || i == candles.size() - 1) {
                java.time.ZonedDateTime date = java.time.Instant.ofEpochSecond(candle.epoch())
                    .atZone(ZoneId.of("Asia/Kolkata"));
                String dateText = "Monthly".equals(period)
                    ? date.format(java.time.format.DateTimeFormatter.ofPattern("MMM yy"))
                    : date.format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy"));
                gc.setFill(Color.DARKSLATEGRAY);
                gc.save();
                gc.translate(x - 20, height - 10);
                gc.rotate(-35);
                gc.fillText(dateText, 0, 0);
                gc.restore();
            }
        }

        gc.setStroke(Color.BLACK);
        gc.strokeLine(left, top, left, height - bottom);
        gc.strokeLine(left, height - bottom, width - right, height - bottom);

        label.setText(String.format(Locale.US,
            "%s (%s) - RSI(14): %.2f | SMA-50: ₹%.2f | SMA-200: ₹%.2f | %s Candles",
            signal.getCompany(), signal.getSymbol(), signal.getRsi(), signal.getSma50(),
            signal.getSma200(), period));
    }

    private void openSelected(StockSignal signal) {
        if (signal == null) return;
        try {
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(URI.create(signal.getUrl()));
        } catch (Exception ex) {
            status.setText("Unable to open link: " + ex.getMessage());
        }
    }

    private void downloadReport(Stage stage) {
        if (signals.isEmpty()) {
            status.setText("No report data available. Refresh news first.");
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Download Stock News Report");
        chooser.setInitialFileName("stock-news-report.csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV files", "*.csv"));
        File file = chooser.showSaveDialog(stage);
        if (file == null) return;

        try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8))) {
            writer.write("Serial,Symbol,Company,News Date,Score,Sentiment,Current Price,Entry Price,Target Price,Stop Loss,Risk:Reward,Hold Days,Headline,Source,URL\n");
            for (StockSignal signal : signals) {
                writer.write(String.join(",",
                    String.valueOf(signal.getSerial()), csv(signal.getSymbol()), csv(signal.getCompany()),
                    csv(signal.getNewsDate()), String.valueOf(signal.getScore()), csv(signal.getSentiment()),
                    price(signal.getCurrentPrice()), price(signal.getEntryPrice()),
                    price(signal.getTargetPrice()), price(signal.getStopLoss()), riskReward(signal),
                    String.valueOf(signal.getHoldDays()), csv(signal.getHeadline()),
                    csv(signal.getSource()), csv(signal.getUrl())));
                writer.newLine();
            }
            status.setText("Report downloaded: " + file.getAbsolutePath());
        } catch (Exception ex) {
            status.setText("Unable to download report: " + ex.getMessage());
        }
    }

    private String price(double value) {
        return value == 0 ? "N/A" : String.format(java.util.Locale.US, "%.2f", value);
    }

    private String csv(String value) {
        if (value == null) return "\"\"";
        return "\"" + value.replace("\"", "\"\"").replace("\r", " ").replace("\n", " ") + "\"";
    }

    private String riskReward(StockSignal signal) {
        return signal.getRiskRewardRatio() == 0
            ? "N/A" : String.format(java.util.Locale.US, "1:%.2f", signal.getRiskRewardRatio());
    }

    private String pnlAmountCsv(StockSignal signal) {
        return !signal.isPnlCalculated() || signal.getQuantity() <= 0 ? "N/A" :
            String.format(java.util.Locale.US, "%.2f", signal.getProfitLossAmount());
    }

    private String pnlPercentCsv(StockSignal signal) {
        return !signal.isPnlCalculated() || signal.getQuantity() <= 0 ? "N/A" :
            String.format(java.util.Locale.US, "%.2f", signal.getProfitLossPercent());
    }

    private void showHelp() {
        Dialog<Void> helpDialog = new Dialog<>();
        helpDialog.setTitle("Stock News Agent Help");
        helpDialog.setHeaderText("Complete application guide");

        TextArea helpContent = new TextArea();
        helpContent.setEditable(false);
        helpContent.setWrapText(true);
        helpContent.setText("TABS\n"
            + "News: shows every matching news recommendation as a separate row.\n"
            + "Analysis: combines all rows for the same company and shows mention count, sources, sentiment totals, best score, and average risk-reward.\n\n"
            + "SENTIMENT\n"
            + "Positive: good/constructive keywords such as profit, growth, contract, approval, surge.\n"
            + "Negative: risk/failure keywords such as loss, decline, fine, downgrade, delay, crash.\n"
            + "Neutral: no strong positive or negative keyword matched.\n"
            + "Example: 'TCS wins a $500 crore contract' is Positive. 'SBI reports a heavy loss' is Negative.\n\n"
            + "SCORE\n"
            + "News less than 24 hours old: 20 base points.\n"
            + "News 24–72 hours old: 10 base points.\n"
            + "Positive headline match: +15. Negative headline match: -15.\n"
            + "Example: a 10-hour-old positive TCS article scores 20 + 15 = 35.\n"
            + "The score is a lightweight screening indicator, not a forecast or a buy/sell signal.\n\n"
            + "PRICE AND TRADING LEVELS\n"
            + "Current Price: latest quote or recent closing price from Yahoo Finance/NSE ticker lookup.\n"
            + "Entry Price: current price used as the estimated entry reference.\n"
            + "Target Price: +5% for Positive, +2% for Neutral/Negative.\n"
            + "Stop Loss: -3% for Positive, -1.5% for Neutral/Negative.\n"
            + "TP/SL remain N/A only when a live or fallback quote cannot be retrieved.\n"
            + "Example: Entry ₹100, TP ₹105, SL ₹97.\n\n"
            + "RISK : REWARD\n"
            + "Reward = Target Price - Entry Price. Risk = Entry Price - Stop Loss.\n"
            + "Example: Entry ₹100, TP ₹105, SL ₹97 gives Reward ₹5, Risk ₹3, Ratio 1 : 1.67.\n"
            + "A higher ratio can mean better potential reward, but it does not guarantee success.\n\n"
            + "ROW HIGHLIGHTING\n"
            + "The same company reported by two or more different sources receives a yellow highlight.\n"
            + "Repeated rows from the same source are bold, but are not highlighted yellow.\n"
            + "Clicking a row gives it a dark-blue background with white text for readability.\n"
            + "This makes cross-source confirmation easier and avoids over-emphasizing repeated duplicates.\n\n"
            + "ANALYSIS TAB\n"
            + "Mentions: number of news rows for the company.\n"
            + "Sources: number of distinct source names reporting the company.\n"
            + "Positive/Negative/Neutral: count of rows in each sentiment category.\n"
            + "Best Score: highest individual news score for that company.\n"
            + "Average Risk:Reward: mean of available risk-reward ratios.\n\n"
            + "HOLDING PERIOD\n"
            + "Positive: 7 days. Neutral: 5 days. Negative: 2 days.\n"
            + "These are only research estimates. Exit sooner if TP, SL, news, or market conditions change.\n\n"
            + "NEWS DATE RANGE AND SOURCES\n"
            + "Only entries published in the previous 7 days are included.\n"
            + "Sources include Moneycontrol, Economic Times, NDTV Profit, Mint, Business Standard, BusinessLine, and Google News searches.\n"
            + "Direct StockEdge or INDMoney proprietary feeds require authorized access and are not assumed here.\n\n"
            + "DOWNLOAD REPORT AND OPEN NEWS\n"
            + "Download Report exports every News-tab row to CSV with all prices and metadata.\n"
            + "Select a row and click Open selected news to view the source article.\n\n"
            + "LIMITATIONS\n"
            + "RSS availability can change. Yahoo quote availability can change. Sentiment is keyword based and may be inaccurate.\n"
            + "Always verify prices, news, fundamentals, market hours, and risk. This tool is not investment advice.\n\n"
            + "PROFIT / LOSS CALCULATOR\n"
            + "Select a stock in the News tab and click Profit / Loss.\n"
            + "Enter Entry Price, Exit Price, and Number of Shares. The app calculates:\n"
            + "P/L Amount = (Exit Price - Entry Price) x Number of Shares.\n"
            + "P/L Percentage = ((Exit Price - Entry Price) / Entry Price) x 100.\n"
            + "Example: Entry ₹100, Exit ₹105, 10 shares = Profit ₹50 and +5.00%.\n"
            + "P/L becomes Loss with a red value when the latest price is below the purchase price.\n"
            + "Click Refresh latest news to recalculate P/L using the newest available live or closing price.\n\n"
            + "CHARTS\n"
            + "Open the Charts tab and select a stock row to view candlestick price history.\n"
            + "Daily shows one candlestick per trading day; Monthly aggregates each month into one candle.\n"
            + "Green candles indicate Close is equal to or above Open. Red candles indicate Close is below Open.\n"
            + "The chart also shows RSI(14), SMA-50, and SMA-200 values.\n"
            + "Yahoo price-history availability determines how much chart data can be displayed.\n\n");

        helpContent.setStyle("-fx-font-size: 14px; -fx-padding: 10;");
        helpContent.setPrefSize(820, 520);
        helpDialog.getDialogPane().setContent(helpContent);
        helpDialog.getDialogPane().setPrefSize(860, 620);
        helpDialog.getDialogPane().getStylesheets().add(getClass().getResource("/stock-news.css").toExternalForm());

        ButtonType closeButton = new ButtonType("Close", ButtonBar.ButtonData.OK_DONE);
        helpDialog.getDialogPane().getButtonTypes().addAll(closeButton);
        helpDialog.showAndWait();
    }

    private void showPnlCalculator(TableView<StockSignal> table) {
        StockSignal signal = table.getSelectionModel().getSelectedItem();
        if (signal == null) {
            status.setText("Select a stock row before calculating profit or loss.");
            return;
        }

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Profit / Loss Calculator");
        dialog.setHeaderText(signal.getSymbol() + " - " + signal.getCompany());

        TextField entryPrice = new TextField(String.format(java.util.Locale.US, "%.2f",
            signal.getEntryPrice() > 0 ? signal.getEntryPrice() : signal.getCurrentPrice()));
        TextField exitPrice = new TextField(String.format(java.util.Locale.US, "%.2f",
            signal.getExitPrice() > 0 ? signal.getExitPrice() : signal.getCurrentPrice()));
        TextField shares = new TextField(String.valueOf(signal.getQuantity() > 0 ? signal.getQuantity() : 1));

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(15));
        grid.add(new Label("Entry Price (₹)"), 0, 0);
        grid.add(entryPrice, 1, 0);
        grid.add(new Label("Exit Price (₹)"), 0, 1);
        grid.add(exitPrice, 1, 1);
        grid.add(new Label("Number of Shares"), 0, 2);
        grid.add(shares, 1, 2);
        dialog.getDialogPane().setContent(grid);

        ButtonType calculate = new ButtonType("Calculate", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(calculate, ButtonType.CANCEL);

        dialog.showAndWait().ifPresent(button -> {
            if (button != calculate) return;
            try {
                double entry = Double.parseDouble(entryPrice.getText().trim());
                double exit = Double.parseDouble(exitPrice.getText().trim());
                int qty = Integer.parseInt(shares.getText().trim());
                if (entry <= 0 || exit <= 0 || qty <= 0) throw new NumberFormatException();

                signal.setEntryPrice(entry);
                signal.setExitPrice(exit);
                signal.setQuantity(qty);
                signal.setPnlCalculated(true);
                calculatePnl(signal);

                double pnlAmount = signal.getProfitLossAmount();
                double pnlPercent = signal.getProfitLossPercent();
                String outcome = pnlAmount > 0 ? "PROFIT" : pnlAmount < 0 ? "LOSS" : "NO CHANGE";
                status.setText(outcome + " for " + qty + " shares of " + signal.getSymbol()
                    + ": ₹" + String.format("%.2f", Math.abs(pnlAmount))
                    + " (" + String.format("%.2f", pnlPercent) + "%)");
                table.refresh();
            } catch (NumberFormatException ex) {
                status.setText("Enter valid Entry Price, Exit Price, and Number of Shares.");
            }
        });
    }

    private void calculatePnl(StockSignal signal) {
        double entry = signal.getEntryPrice();
        double exit = signal.getExitPrice();
        int qty = signal.getQuantity();
        if (entry <= 0 || exit <= 0 || qty <= 0) {
            signal.setProfitLossAmount(0);
            signal.setProfitLossPercent(0);
            return;
        }
        double amount = (exit - entry) * qty;
        double percent = ((exit - entry) / entry) * 100.0;
        signal.setProfitLossAmount(amount);
        signal.setProfitLossPercent(percent);
    }

    private TableCell<StockSignal, Double> pnlAmountCell(boolean percent) {
        return new TableCell<>() {
            @Override
            protected void updateItem(Double value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || value == null || signalQuantityMissing(getTableRow().getItem())) {
                    setText("N/A");
                    setStyle("-fx-text-fill: #777777;");
                    return;
                }
                if (value > 0) {
                    setText(percent ? String.format("+%.2f%%", value)
                        : String.format("+₹%.2f", value));
                    setStyle("-fx-text-fill: #147a2c; -fx-font-weight: bold;");
                } else if (value < 0) {
                    setText(percent ? String.format("%.2f%%", value)
                        : String.format("-₹%.2f", Math.abs(value)));
                    setStyle("-fx-text-fill: #b32121; -fx-font-weight: bold;");
                } else {
                    setText(percent ? "0.00%" : "₹0.00");
                    setStyle("-fx-text-fill: #555555;");
                }
            }
        };
    }

    private boolean signalQuantityMissing(StockSignal signal) {
        return signal == null || !signal.isPnlCalculated() || signal.getQuantity() <= 0;
    }

    public static void main(String[] args) {
        launch(args);
    }

    public static class AnalysisRow {
        private final javafx.beans.property.StringProperty symbol = new javafx.beans.property.SimpleStringProperty();
        private final javafx.beans.property.StringProperty company = new javafx.beans.property.SimpleStringProperty();
        private final javafx.beans.property.IntegerProperty mentions = new javafx.beans.property.SimpleIntegerProperty();
        private final javafx.beans.property.IntegerProperty sourceCount = new javafx.beans.property.SimpleIntegerProperty();
        private final javafx.beans.property.StringProperty sourceNames = new javafx.beans.property.SimpleStringProperty();
        private final javafx.beans.property.IntegerProperty positiveCount = new javafx.beans.property.SimpleIntegerProperty();
        private final javafx.beans.property.IntegerProperty negativeCount = new javafx.beans.property.SimpleIntegerProperty();
        private final javafx.beans.property.IntegerProperty neutralCount = new javafx.beans.property.SimpleIntegerProperty();
        private final javafx.beans.property.IntegerProperty bestScore = new javafx.beans.property.SimpleIntegerProperty();
        private final javafx.beans.property.DoubleProperty averageRiskReward = new javafx.beans.property.SimpleDoubleProperty();

        private final Set<String> sources = new HashSet<>();
        private double riskRewardTotal;
        private int riskRewardValues;

        AnalysisRow(String symbol, String company) {
            this.symbol.set(symbol);
            this.company.set(company);
        }

        void add(StockSignal signal) {
            mentions.set(mentions.get() + 1);
            if (signal.getSource() != null && !signal.getSource().isBlank()) sources.add(signal.getSource());
            sourceCount.set(sources.size());
            sourceNames.set(String.join(", ", sources.stream().sorted().toList()));

            if ("Positive".equals(signal.getSentiment())) positiveCount.set(positiveCount.get() + 1);
            else if ("Negative".equals(signal.getSentiment())) negativeCount.set(negativeCount.get() + 1);
            else neutralCount.set(neutralCount.get() + 1);

            bestScore.set(Math.max(bestScore.get(), signal.getScore()));
            if (signal.getRiskRewardRatio() > 0) {
                riskRewardTotal += signal.getRiskRewardRatio();
                riskRewardValues++;
                averageRiskReward.set(riskRewardTotal / riskRewardValues);
            }
        }

        public String getSymbol() { return symbol.get(); }
        public String getCompany() { return company.get(); }
        public int getMentions() { return mentions.get(); }
        public int getSourceCount() { return sourceCount.get(); }
        public String getSourceNames() { return sourceNames.get(); }
        public int getPositiveCount() { return positiveCount.get(); }
        public int getNegativeCount() { return negativeCount.get(); }
        public int getNeutralCount() { return neutralCount.get(); }
        public int getBestScore() { return bestScore.get(); }
        public double getAverageRiskReward() { return averageRiskReward.get(); }
    }
}
