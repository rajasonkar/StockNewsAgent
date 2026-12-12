# Indian Stock News Agent

A JavaFX desktop application that reads public RSS news feeds, identifies listed Indian companies, performs simple keyword sentiment analysis, and ranks recent news-based candidates.

## Included sources
- Moneycontrol RSS
- Economic Times Markets RSS
- NDTV Profit RSS

StockEdge does not provide a universal public RSS feed in this project. Its data/API should be added only through an authorized integration.

## Run in Eclipse
1. Open Eclipse and choose **File > Import > Existing Maven Projects**.
2. Select `C:\StockNewsAgent`.
3. Right-click `StockNewsApp.java` and choose **Run As > Java Application**.

## Run from terminal
```powershell
cd C:\StockNewsAgent
C:\StockNewsAgent\apache-maven-3.9.11\bin\mvn.cmd javafx:run
```

## Important
This is a research tool, not a guarantee or recommendation to buy. Validate live prices, fundamentals, technical levels, and news before trading. Scoring is based on a lightweight rule-based sentiment model and should not be considered financial advice.
