package com.stocknews;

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

import java.awt.Desktop;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class StockNewsApp extends Application {
    private final ObservableList<StockSignal> signals = FXCollections.observableArrayList();
    private final ObservableList<AnalysisRow> analysisRows = FXCollections.observableArrayList();
    private final NewsAgent agent = new NewsAgent();
    private final Label status = new Label("Ready");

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

        Label disclaimer = new Label("Research tool only — estimates are not investment advice. Verify live prices before trading.");
        disclaimer.setStyle("-fx-text-fill: #a33;");

        HBox controls = new HBox(10, refresh, openNews, download, help);
        controls.setStyle("-fx-background-color: white;");

        BorderPane content = new BorderPane(tabPane);
        content.setStyle("-fx-background-color: white;");
        VBox top = new VBox(8, controls, status, disclaimer);
        top.setStyle("-fx-background-color: white;");
        top.setPadding(new Insets(10));
        content.setTop(top);
        content.setPadding(new Insets(0, 10, 10, 10));

        ScrollPane applicationScroller = new ScrollPane(content);
        applicationScroller.setFitToWidth(false);
        applicationScroller.setFitToHeight(true);
        applicationScroller.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        applicationScroller.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        applicationScroller.setPannable(true);
        content.setPrefWidth(1800);

        Scene scene = new Scene(applicationScroller, 1320, 620);
        scene.getStylesheets().add(getClass().getResource("/stock-news.css").toExternalForm());
        scene.getRoot().setStyle("-fx-base: white; -fx-background-color: white;"
            + " -fx-control-inner-background: white; -fx-focus-color: transparent;");

        stage.setTitle("Indian Stock News Agent");
        stage.setScene(scene);
        stage.setMaximized(true);
        stage.show();
        refresh.fire();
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

        table.getColumns().addAll(List.of(symbol, company, mentions, sources, sourceNames,
            positive, negative, neutral, bestScore, avgRR));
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
            signals.setAll(task.getValue());
            updateAnalysis(task.getValue());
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
            + "Always verify prices, news, fundamentals, market hours, and risk. This tool is not investment advice.");

        helpContent.setStyle("-fx-font-size: 14px; -fx-padding: 10;");
        helpContent.setPrefSize(820, 520);
        helpDialog.getDialogPane().setContent(helpContent);
        helpDialog.getDialogPane().setPrefSize(860, 620);
        helpDialog.getDialogPane().getStylesheets().add(getClass().getResource("/stock-news.css").toExternalForm());

        ButtonType closeButton = new ButtonType("Close", ButtonBar.ButtonData.OK_DONE);
        helpDialog.getDialogPane().getButtonTypes().addAll(closeButton);
        helpDialog.showAndWait();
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
