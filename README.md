# Jarvis Telegram Bot

Intelligent Telegram bot powered by OpenRouter AI with multimodal support (text + images).

## Features

- 🤖 **AI Integration**: Uses OpenRouter API with dynamic model selection
- 🖼️ **Vision Support**: Automatically selects vision-capable models for image analysis
- 🌐 **Web Scraping**: Fetches and analyzes content from URLs
- 📝 **Chat History**: Maintains conversation context
- 🔄 **Smart Model Selection**: Automatic health checks and fallback mechanisms
- 🇷🇺 **Russian Language**: Configured to respond in Russian

## Project Structure

```
src/main/java/org/home/
├── config/          # Configuration classes
│   ├── BotConfig.java      # Main configuration (API keys, settings)
│   └── Constants.java      # Application constants
├── telegram/        # Telegram API integration
│   └── TelegramApiClient.java
├── ai/             # AI/ML integration
│   ├── OpenRouterClient.java
│   └── ModelSelector.java
├── util/           # Utility classes
│   ├── HistoryManager.java
│   ├── ImageUtil.java
│   └── WebScraper.java
└── TelegramBot.java        # Main bot coordinator
```

## Setup

1. **Clone the repository**
   ```bash
   git clone <your-repo-url>
   cd jarvis-telegram-bot
   ```

2. **Configure API keys**
   
   Create `src/main/java/org/home/config/BotConfig.java`:
   ```java
   package org.home.config;
   
   public class BotConfig {
       private static final String BOT_TOKEN = "YOUR_TELEGRAM_BOT_TOKEN";
       private static final long ALLOWED_USER_ID = YOUR_USER_ID;
       private static final String OPENROUTER_API_KEY = "YOUR_OPENROUTER_API_KEY";
       // ... rest of configuration
   }
   ```

3. **Build and run**
   ```bash
   mvn clean compile
   mvn exec:java
   ```

## Usage

Send messages to your bot:
- Regular text: `jv <your question>` (keyword `jv` triggers AI)
- With URL: `jv что по этой ссылке <url>` (scrapes and analyzes)
- With image: Send image with caption `jv что на картинке?`
- Commands: `/models` - list available AI models

## Configuration

Key settings in `BotConfig.java`:
- `MAX_HISTORY_SIZE`: Chat history limit (default: 30)
- `MODEL_CACHE_DURATION_MINUTES`: Model selection cache (default: 10 min)
- `HTTP_*_TIMEOUT`: API request timeouts (default: 60s)
- `SYSTEM_PROMPT`: AI personality and instructions

## Requirements

- Java 11+
- Maven 3.6+
- Telegram Bot Token (from [@BotFather](https://t.me/BotFather))
- OpenRouter API Key (from [openrouter.ai](https://openrouter.ai))

## License

MIT License
