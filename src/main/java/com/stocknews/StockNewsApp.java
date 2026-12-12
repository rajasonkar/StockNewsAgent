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
import javafx.stage.Stage;

import java.awt.Desktop;
import java.net.URI;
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

        Label disclaimer = new Label("Research tool only — not investment advice. Verify news and prices before trading.");
        disclaimer.setStyle("-fx-text-fill: #a33;");

        HBox controls = new HBox(10, refresh, openNews);
        BorderPane root = new BorderPane(table);
        VBox top = new VBox(8, controls, status, disclaimer);
        top.setPadding(new Insets(10));
        root.setTop(top);
        root.setPadding(new Insets(0, 10, 10, 10));

        Scene scene = new Scene(root, 1120, 620);
        stage.setTitle("Indian Stock News Agent");
        stage.setScene(scene);
        stage.show();
        refresh.fire();
    }

    private TableView<StockSignal> createTable() {
        TableView<StockSignal> table = new TableView<>(signals);

        TableColumn<StockSignal, String> symbol = new TableColumn<>("Symbol");
        symbol.setPrefWidth(95);
        symbol.setCellValueFactory(new PropertyValueFactory<>("symbol"));

        TableColumn<StockSignal, String> company = new TableColumn<>("Company");
        company.setPrefWidth(180);
        company.setCellValueFactory(new PropertyValueFactory<>("company"));

        TableColumn<StockSignal, Integer> score = new TableColumn<>("Score");
        score.setPrefWidth(75);
        score.setCellValueFactory(new PropertyValueFactory<>("score"));

        TableColumn<StockSignal, String> sentiment = new TableColumn<>("Sentiment");
        sentiment.setPrefWidth(90);
        sentiment.setCellValueFactory(new PropertyValueFactory<>("sentiment"));

        TableColumn<StockSignal, String> headline = new TableColumn<>("Latest headline");
        headline.setPrefWidth(450);
        headline.setCellValueFactory(new PropertyValueFactory<>("headline"));

        TableColumn<StockSignal, String> source = new TableColumn<>("Source");
        source.setPrefWidth(115);
        source.setCellValueFactory(new PropertyValueFactory<>("source"));

        table.getColumns().addAll(List.of(symbol, company, score, sentiment, headline, source));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        return table;
    }

    private void refreshNews(TableView<StockSignal> table, Button refresh) {
        refresh.setDisable(true);
        status.setText("Fetching and analysing news...");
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

    public static void main(String[] args) {
        launch(args);
    }
}
