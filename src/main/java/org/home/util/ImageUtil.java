package org.home.util;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.home.config.BotConfig;
import org.home.config.Constants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Base64;

/**
 * Handles image downloading and processing for Telegram photos.
 */
public class ImageUtil {

    private static final Logger logger = LoggerFactory.getLogger(ImageUtil.class);
    private final OkHttpClient client;
    private final Gson gson;
    private final String botToken;

    public ImageUtil(OkHttpClient client) {
        this.client = client;
        this.gson = new Gson();
        this.botToken = BotConfig.getBotToken();
    }

    /**
     * Gets the file ID of the largest photo from a photo array.
     * 
     * @param photos JsonArray of photo objects
     * @return File ID of the largest photo
     */
    public String getLargestPhotoFileId(JsonArray photos) {
        String fileId = "";
        int maxSize = 0;
        for (JsonElement photo : photos) {
            JsonObject p = photo.getAsJsonObject();
            int size = p.get("file_size").getAsInt();
            if (size > maxSize) {
                maxSize = size;
                fileId = p.get("file_id").getAsString();
            }
        }
        return fileId;
    }

    /**
     * Downloads a photo from Telegram and converts it to Base64.
     * 
     * @param fileId Telegram file ID
     * @return Base64 encoded image string, or null if failed
     */
    public String downloadPhotoAsBase64(String fileId) {
        try {
            // 1. Get File Path
            String telegramApiUrl = Constants.TELEGRAM_API_BASE + botToken;
            Request request = new Request.Builder()
                    .url(telegramApiUrl + "/getFile?file_id=" + fileId)
                    .build();

            String filePath = "";
            try (Response response = client.newCall(request).execute()) {
                if (!response.isSuccessful())
                    return null;
                JsonObject json = gson.fromJson(response.body().string(), JsonObject.class);
                filePath = json.getAsJsonObject("result").get("file_path").getAsString();
            }

            // 2. Download File
            String downloadUrl = "https://api.telegram.org/file/bot" + botToken + "/" + filePath;
            Request downloadRequest = new Request.Builder().url(downloadUrl).build();

            try (Response response = client.newCall(downloadRequest).execute()) {
                if (!response.isSuccessful())
                    return null;
                byte[] imageBytes = response.body().bytes();
                return Base64.getEncoder().encodeToString(imageBytes);
            }
        } catch (Exception e) {
            logger.error("Error downloading photo", e);
            return null;
        }
    }

    /**
     * Creates a multimodal message object with text and image.
     * 
     * @param textContent The text content
     * @param base64Image The base64 encoded image
     * @return JsonObject representing the multimodal message
     */
    public JsonObject createMultimodalMessage(String textContent, String base64Image) {
        JsonObject multimodalMsg = new JsonObject();
        multimodalMsg.addProperty("role", "user");
        JsonArray contentArray = new JsonArray();

        JsonObject textPart = new JsonObject();
        textPart.addProperty("type", "text");
        textPart.addProperty("text", textContent.isEmpty() ? Constants.IMAGE_DESCRIPTION_DEFAULT : textContent);
        contentArray.add(textPart);

        JsonObject imagePart = new JsonObject();
        imagePart.addProperty("type", "image_url");
        JsonObject imageUrl = new JsonObject();
        imageUrl.addProperty("url", Constants.IMAGE_BASE64_PREFIX + base64Image);
        imagePart.add("image_url", imageUrl);
        contentArray.add(imagePart);

        multimodalMsg.add("content", contentArray);
        return multimodalMsg;
    }
}
