# Jarvis Telegram Bot

Intelligent Telegram bot with OpenRouter AI, vision support, and AI Orchestrator for smart model selection.

## Features

- 🤖 **AI Orchestrator**: Intelligent request analysis with automatic tool selection
- 🧠 **Dynamic Model Selection**: Automatically chooses specialized models (vision/code/math/general)
- 🛠️ **Tool Integration**: Time/date tool with extensible tool framework
- 🖼️ **Vision Support**: Automatic vision model selection for image analysis
- 🌐 **Web Scraping**: Fetches and analyzes content from URLs
- 📝 **Chat History**: Maintains conversation context
- 🔄 **Smart Fallback**: Automatic health checks and model fallback
- 🇷🇺 **Russian Language**: Configured to respond in Russian
- 📊 **Advanced Logging**: Time-based log rotation with sequential numbering

## How It Works

The bot uses an **AI Orchestrator** that analyzes each user request to:
1. Determine which tools are needed (e.g., time, calculator)
2. Select the most appropriate AI model:
   - **Vision models** for images
   - **Code models** for programming questions
   - **Math models** for calculations
   - **General models** for everything else
3. Execute tools and enrich the context
4. Send optimized request to the selected specialized model

## Project Structure

```
src/main/java/org/home/
├── config/          # Configuration classes
│   ├── BotConfig.java      # Main configuration (API keys, settings)
│   └── Constants.java      # Application constants
├── telegram/        # Telegram API integration
│   └── TelegramApiClient.java
├── ai/             # AI/ML integration
│   ├── OpenRouterClient.java    # OpenRouter API client
│   ├── ModelSelector.java       # Dynamic model selection
│   ├── Orchestrator.java        # AI Orchestrator
│   ├── OrchestratorDecision.java
│   └── OrchestratorResponse.java
├── tools/          # Tool implementations
│   ├── Tool.java               # Tool interface
│   └── TimeTool.java           # Time/date tool
├── util/           # Utility classes
│   ├── HistoryManager.java
│   ├── ImageUtil.java
│   └── WebScraper.java
└── TelegramBot.java        # Main bot coordinator
```

## Setup

1. **Clone the repository**
   ```bash
   git clone https://github.com/borntoknow/jarvis-telegram-bot.git
   cd jarvis-telegram-bot
   ```

2. **Configure API keys**
   
   Copy template and configure:
   ```bash
   cp src/main/java/org/home/config/BotConfig.java.template src/main/java/org/home/config/BotConfig.java
   # Edit BotConfig.java with your credentials
   ```

3. **Build and run**
   ```bash
   mvn clean compile
   mvn exec:java
   ```

## Usage

Send messages to your bot:
- **Regular text**: `jv <your question>` (keyword `jv` triggers AI)
- **With URL**: `jv что по этой ссылке <url>` (scrapes and analyzes)
- **With image**: Send image with caption `jv что на картинке?`
- **Time queries**: `jv Сколько дней до Нового Года?` (uses TimeTool + math model)
- **Code requests**: `jv Напиши сортировку на Python` (uses code model)
- **Commands**: `/models` - list available AI models

### Orchestrator Examples

The AI Orchestrator automatically routes requests to the best model:

**Time/Date Query:**
```
User: jv Какое сегодня число?
Orchestrator: tools=["time"], model="general"
Response: Uses TimeTool + Llama 70B
```

**Code Generation:**
```
User: jv Напиши функцию факториала
Orchestrator: model="code"
Response: Uses Qwen Coder 32B
```

**Math Problem:**
```
User: jv Посчитай 157 * 89
Orchestrator: model="math"
Response: Uses Qwen 2.5 72B
```

**Image Analysis:**
```
User: [sends photo] jv что на картинке?
Orchestrator: model="vision"
Response: Uses Gemini 2.0 Flash
```

## Configuration

Key settings in `BotConfig.java`:
- `MAX_HISTORY_SIZE`: Chat history limit (default: 30)
- `MODEL_CACHE_DURATION_MINUTES`: Model selection cache (default: 10 min)
- `HTTP_*_TIMEOUT`: API request timeouts (default: 60s)
- `SYSTEM_PROMPT`: AI personality and instructions
- `FALLBACK_MODEL`: Default model when others fail

## Requirements

- Java 11+
- Maven 3.6+
- Telegram Bot Token (from [@BotFather](https://t.me/BotFather))
- OpenRouter API Key (from [openrouter.ai](https://openrouter.ai))

## License

MIT License
