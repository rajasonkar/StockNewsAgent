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
    private final DoubleProperty currentPrice = new SimpleDoubleProperty();
    private final DoubleProperty entryPrice = new SimpleDoubleProperty();
    private final DoubleProperty targetPrice = new SimpleDoubleProperty();
    private final DoubleProperty stopLoss = new SimpleDoubleProperty();
    private final DoubleProperty riskRewardRatio = new SimpleDoubleProperty();

    public StockSignal(String symbol, String company, int score, String sentiment,
                       String headline, String source, String url,
                       double currentPrice, double entryPrice, double targetPrice, double stopLoss,
                       double riskRewardRatio) {
        this.symbol.set(symbol);
        this.company.set(company);
        this.score.set(score);
        this.sentiment.set(sentiment);
        this.headline.set(headline);
        this.source.set(source);
        this.url.set(url);
        this.currentPrice.set(currentPrice);
        this.entryPrice.set(entryPrice);
        this.targetPrice.set(targetPrice);
        this.stopLoss.set(stopLoss);
        this.riskRewardRatio.set(riskRewardRatio);
    }

    public String getSymbol() { return symbol.get(); }
    public String getCompany() { return company.get(); }
    public int getScore() { return score.get(); }
    public String getSentiment() { return sentiment.get(); }
    public String getHeadline() { return headline.get(); }
    public String getSource() { return source.get(); }
    public String getUrl() { return url.get(); }
    public double getCurrentPrice() { return currentPrice.get(); }
    public double getEntryPrice() { return entryPrice.get(); }
    public double getTargetPrice() { return targetPrice.get(); }
    public double getStopLoss() { return stopLoss.get(); }
    public double getRiskRewardRatio() { return riskRewardRatio.get(); }
}