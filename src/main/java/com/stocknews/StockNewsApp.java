package com.stocknews;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.*;
import javafx.collections.*;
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
import java.util.List;

public class StockNewsApp extends Application {
    private final ObservableList<StockSignal> signals = FXCollections.observableArrayList();
    private final NewsAgent agent = new NewsAgent();
    private final Label status = new Label("Ready");

    @Override
    public void start(Stage stage) {
        TableView<StockSignal> table = createTable();
        table.setItems(signals);

        Button refresh = new Button("Refresh latest news");
        refresh.setOnAction(e -> refreshNews(table, refresh));
        Button openNews = new Button("Open selected news");
        openNews.setOnAction(e -> openSelected(table.getSelectionModel().getSelectedItem()));
        Button download = new Button("Download Report");
        download.setOnAction(e -> downloadReport(stage));
        Button help = new Button("Help");
        help.setOnAction(e -> showHelp());

        Label disclaimer = new Label("Research tool only — estimates are not investment advice. Verify live prices before trading.");
        disclaimer.setStyle("-fx-text-fill: #a33;");

        HBox controls = new HBox(10, refresh, openNews, download, help);
        controls.setStyle("-fx-background-color: white;");
        BorderPane root = new BorderPane(table);
        root.setStyle("-fx-background-color: white;");
        VBox top = new VBox(8, controls, status, disclaimer);
        top.setStyle("-fx-background-color: white;");
        top.setPadding(new Insets(10));
        root.setTop(top);
        root.setPadding(new Insets(0, 10, 10, 10));

        ScrollPane applicationScroller = new ScrollPane(root);
        applicationScroller.setFitToWidth(true);
        applicationScroller.setFitToHeight(true);
        applicationScroller.setPannable(true);
        applicationScroller.setStyle("-fx-background-color: white; -fx-background: white;");

        Scene scene = new Scene(applicationScroller, 1320, 620);
        scene.getStylesheets().add(getClass().getResource("/stock-news.css").toExternalForm());
        scene.getRoot().setStyle("-fx-base: white; -fx-background-color: white;"
            + " -fx-control-inner-background: white;"
            + " -fx-focus-color: transparent; -fx-faint-focus-color: transparent;");
        stage.setTitle("Indian Stock News Agent");
        stage.setScene(scene);
        stage.setMaximized(true);
        stage.show();
        refresh.fire();
    }

    private TableView<StockSignal> createTable() {
        TableView<StockSignal> table = new TableView<>();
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
                private boolean selectionListenerAdded;

                private void applyRowStyle() {
                    StockSignal item = getItem();
                    if (item == null || isEmpty()) {
                        setStyle("-fx-background-color: white;");
                        return;
                    }
                    long count = signals.stream()
                        .filter(signal -> signal.getSymbol().equals(item.getSymbol()))
                        .count();
                    if (isSelected()) {
                        setStyle("-fx-background-color: #1f4e78; -fx-text-fill: white;"
                            + " -fx-text-background-color: white; -fx-font-weight: bold;");
                    } else if (count > 1) {
                        setStyle("-fx-background-color: #fff0b3; -fx-text-fill: #111111;"
                            + " -fx-text-background-color: #111111; -fx-font-weight: bold;");
                    } else {
                        setStyle("-fx-background-color: white; -fx-text-fill: #111111;"
                            + " -fx-text-background-color: #111111;");
                    }
                }

                @Override
                protected void updateItem(StockSignal item, boolean empty) {
                    super.updateItem(item, empty);
                    if (!selectionListenerAdded) {
                        selectionListenerAdded = true;
                        selectedProperty().addListener((observable, oldValue, newValue) -> applyRowStyle());
                    }
                    applyRowStyle();
                }
            };
            return row;
        });
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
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
            ? "N/A"
            : String.format(java.util.Locale.US, "1:%.2f", signal.getRiskRewardRatio());
    }

    private void showHelp() {
        Dialog<Void> helpDialog = new Dialog<>();
        helpDialog.setTitle("Stock News Agent Help");
        helpDialog.setHeaderText("How to use the application");

        TextArea helpContent = new TextArea();
        helpContent.setEditable(false);
        helpContent.setWrapText(true);
        helpContent.setText("SENTIMENT\n"
            + "Sentiment describes whether a news headline is positive, negative, or neutral.\n"
            + "Example: 'TCS wins a large contract' is Positive; 'SBI reports heavy losses' is Negative.\n\n"
            + "SCORE\n"
            + "Score combines news age and sentiment:\n"
            + "- News less than 24 hours old: +20 points\n"
            + "- News 24–72 hours old: +10 points\n"
            + "- Positive sentiment: +15 per positive news match\n"
            + "- Negative sentiment: -15 per negative news match\n"
            + "Example: A 10-hour-old positive TCS headline may receive 35 points (20 + 15).\n\n"
            + "RISK : REWARD RATIO\n"
            + "Risk is the difference from Entry Price to Stop Loss. Reward is the difference from Entry Price to Target Price.\n"
            + "Example: Entry ₹100, Target ₹105, SL ₹97 means Reward ₹5, Risk ₹3, and the ratio is 1 : 1.67.\n"
            + "Higher reward relative to risk is generally better, but verify market conditions before trading.\n\n"
            + "MULTIPLE NEWS OR STOCKS\n"
            + "One news article mentioning TCS and Infosys creates a separate row for each stock.\n"
            + "If TCS appears in two news articles, both TCS rows are highlighted yellow.\n"
            + "Target and stop-loss values are estimated percentages and are not guaranteed prices.\n\n"
            + "SUGGESTED HOLDING PERIOD\n"
            + "Positive news: 7 days, Neutral news: 5 days, Negative news: 2 days.\n"
            + "Example: A positive TCS setup with TP ₹105 and SL ₹97 could be reviewed after 7 days.\n"
            + "Holding estimates are not guarantees; exit earlier if price or news conditions change.\n\n"
            + "NEWS DATE RANGE\n"
            + "Only news published within the most recent 7 days is shown.\n"
            + "Older RSS entries are excluded, and entries without a valid publication date are skipped.\n\n"
            + "NEWS SOURCES\n"
            + "Moneycontrol, Economic Times, NDTV Profit, Mint, Business Standard, and BusinessLine.\n"
            + "Additional Google News searches cover HDFC, StockEdge, and INDMoney topics.\n"
            + "Direct proprietary feeds from StockEdge and INDMoney are not added unless authorized.\n\n"

            + "USE\n"
            + "1. Refresh to load all current news and prices.\n"
            + "2. Scroll vertically or horizontally to review every recommendation.\n"
            + "3. Select a row to read it clearly; selected rows use a dark blue background.\n"
            + "4. Open the selected news or download the complete CSV report.\n\n"
            + "This tool is for research only and not investment advice.");
        helpContent.setStyle("-fx-font-size: 14px; -fx-padding: 10;");
        helpContent.setPrefSize(820, 520);
        helpDialog.getDialogPane().setContent(helpContent);
        helpDialog.getDialogPane().setPrefSize(860, 620);
        helpDialog.getDialogPane().getStylesheets().add(
            getClass().getResource("/stock-news.css").toExternalForm());

        ButtonType closeButton = new ButtonType("Close", ButtonBar.ButtonData.OK_DONE);
        helpDialog.getDialogPane().getButtonTypes().addAll(closeButton);

        helpDialog.setResultConverter(dialogButton -> {
            if (dialogButton == closeButton) {
                return null;
            }
            return null;
        });

        helpDialog.showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
