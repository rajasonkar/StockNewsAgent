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
    private final IntegerProperty serial = new SimpleIntegerProperty();
    private final StringProperty newsDate = new SimpleStringProperty();
    private final IntegerProperty holdDays = new SimpleIntegerProperty();
    private final IntegerProperty quantity = new SimpleIntegerProperty();
    private final DoubleProperty profitLossAmount = new SimpleDoubleProperty();
    private final DoubleProperty profitLossPercent = new SimpleDoubleProperty();
    private final BooleanProperty pnlCalculated = new SimpleBooleanProperty(false);
    private final DoubleProperty exitPrice = new SimpleDoubleProperty();
    private final DoubleProperty rsi = new SimpleDoubleProperty();
    private final DoubleProperty sma50 = new SimpleDoubleProperty();
    private final DoubleProperty sma200 = new SimpleDoubleProperty();

    public StockSignal(String symbol, String company, int score, String sentiment,
                       String headline, String source, String url,
                       double currentPrice, double entryPrice, double targetPrice, double stopLoss,
                       double riskRewardRatio, int serial, String newsDate, int holdDays) {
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
        this.serial.set(serial);
        this.newsDate.set(newsDate);
        this.holdDays.set(holdDays);
        this.quantity.set(1);
        this.profitLossAmount.set(0);
        this.profitLossPercent.set(0);
        this.exitPrice.set(currentPrice);
        this.rsi.set(0);
        this.sma50.set(0);
        this.sma200.set(0);
    }

    public void setSerial(int serial) { this.serial.set(serial); }
    public void setSymbol(String symbol) { this.symbol.set(symbol); }
    public void setCompany(String company) { this.company.set(company); }
    public void setScore(int score) { this.score.set(score); }
    public void setSentiment(String sentiment) { this.sentiment.set(sentiment); }
    public void setHeadline(String headline) { this.headline.set(headline); }
    public void setSource(String source) { this.source.set(source); }
    public void setUrl(String url) { this.url.set(url); }
    public void setCurrentPrice(double currentPrice) { this.currentPrice.set(currentPrice); }
    public void setEntryPrice(double entryPrice) { this.entryPrice.set(entryPrice); }
    public void setTargetPrice(double targetPrice) { this.targetPrice.set(targetPrice); }
    public void setStopLoss(double stopLoss) { this.stopLoss.set(stopLoss); }
    public void setRiskRewardRatio(double riskRewardRatio) { this.riskRewardRatio.set(riskRewardRatio); }
    public void setNewsDate(String newsDate) { this.newsDate.set(newsDate); }
    public void setHoldDays(int holdDays) { this.holdDays.set(holdDays); }
    public void setQuantity(int quantity) { this.quantity.set(quantity); }
    public void setProfitLossAmount(double profitLossAmount) { this.profitLossAmount.set(profitLossAmount); }
    public void setProfitLossPercent(double profitLossPercent) { this.profitLossPercent.set(profitLossPercent); }
    public void setPnlCalculated(boolean pnlCalculated) { this.pnlCalculated.set(pnlCalculated); }
    public void setExitPrice(double exitPrice) { this.exitPrice.set(exitPrice); }
    public void setRsi(double rsi) { this.rsi.set(rsi); }
    public void setSma50(double sma50) { this.sma50.set(sma50); }
    public void setSma200(double sma200) { this.sma200.set(sma200); }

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
    public int getSerial() { return serial.get(); }
    public String getNewsDate() { return newsDate.get(); }
    public int getHoldDays() { return holdDays.get(); }
    public int getQuantity() { return quantity.get(); }
    public double getProfitLossAmount() { return profitLossAmount.get(); }
    public double getProfitLossPercent() { return profitLossPercent.get(); }
    public boolean isPnlCalculated() { return pnlCalculated.get(); }
    public double getExitPrice() { return exitPrice.get(); }
    public double getRsi() { return rsi.get(); }
    public double getSma50() { return sma50.get(); }
    public double getSma200() { return sma200.get(); }
}