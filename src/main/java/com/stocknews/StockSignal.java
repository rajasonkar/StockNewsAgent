package com.stocknews;

import javafx.beans.property.*;

public class StockSignal {
    private final StringProperty symbol = new SimpleStringProperty();
    private final StringProperty company = new SimpleStringProperty();
    private final IntegerProperty score = new SimpleIntegerProperty();
    private final StringProperty sentiment = new SimpleStringProperty();
    private final StringProperty headline = new SimpleStringProperty();
    private final StringProperty source = new SimpleStringProperty();
    private final StringProperty url = new SimpleStringProperty();

    public StockSignal(String symbol, String company, int score, String sentiment,
                       String headline, String source, String url) {
        this.symbol.set(symbol);
        this.company.set(company);
        this.score.set(score);
        this.sentiment.set(sentiment);
        this.headline.set(headline);
        this.source.set(source);
        this.url.set(url);
    }

    public String getSymbol() { return symbol.get(); }
    public String getCompany() { return company.get(); }
    public int getScore() { return score.get(); }
    public String getSentiment() { return sentiment.get(); }
    public String getHeadline() { return headline.get(); }
    public String getSource() { return source.get(); }
    public String getUrl() { return url.get(); }
}
