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
        BorderPane root = new BorderPane(table);
        VBox top = new VBox(8, controls, status, disclaimer);
        top.setPadding(new Insets(10));
        root.setTop(top);
        root.setPadding(new Insets(0, 10, 10, 10));

        Scene scene = new Scene(root, 1320, 620);
        stage.setTitle("Indian Stock News Agent");
        stage.setScene(scene);
        stage.show();
        refresh.fire();
    }

    private TableView<StockSignal> createTable() {
        TableView<StockSignal> table = new TableView<>(signals);

        TableColumn<StockSignal, String> symbol = new TableColumn<>("Symbol");
        symbol.setPrefWidth(90);
        symbol.setCellValueFactory(new PropertyValueFactory<>("symbol"));

        TableColumn<StockSignal, String> company = new TableColumn<>("Company");
        company.setPrefWidth(155);
        company.setCellValueFactory(new PropertyValueFactory<>("company"));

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

        TableColumn<StockSignal, String> headline = new TableColumn<>("Latest headline");
        headline.setPrefWidth(260);
        headline.setCellValueFactory(new PropertyValueFactory<>("headline"));

        TableColumn<StockSignal, String> source = new TableColumn<>("Source");
        source.setPrefWidth(100);
        source.setCellValueFactory(new PropertyValueFactory<>("source"));

        table.getColumns().addAll(List.of(symbol, company, score, sentiment, current, entry, target, stop, headline, source));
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
            writer.write("Symbol,Company,Score,Sentiment,Current Price,Entry Price,Target Price,Stop Loss,Headline,Source,URL\n");
            for (StockSignal signal : signals) {
                writer.write(String.join(",",
                    csv(signal.getSymbol()), csv(signal.getCompany()), String.valueOf(signal.getScore()),
                    csv(signal.getSentiment()), price(signal.getCurrentPrice()), price(signal.getEntryPrice()),
                    price(signal.getTargetPrice()), price(signal.getStopLoss()), csv(signal.getHeadline()),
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

    private void showHelp() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Stock News Agent Help");
        alert.setHeaderText("How to use the application");
        alert.setContentText("1. Refresh latest news to scan RSS feeds.\n"
            + "2. Live current prices are fetched when available.\n"
            + "3. Entry Price equals the latest price; Target Price and Stop Loss are estimated risk levels.\n"
            + "4. TP is 5% above positive setups or 2% above neutral/negative setups.\n"
            + "5. SL is 3% below positive setups or 1.5% below neutral/negative setups.\n"
            + "6. Select a row and click Open selected news for the source article.\n"
            + "7. Download Report exports all visible signals to CSV.\n\n"
            + "These values are estimates for research only, not financial advice.");
        alert.showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}