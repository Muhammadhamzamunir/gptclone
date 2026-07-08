package com.paf.gpt.chat.service;

import com.paf.gpt.chat.entity.ChatMessage;
import com.paf.gpt.chat.entity.ChatMessageFile;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
public class FileStorageService {

    @Value("${app.upload.path}")
    private String uploadPath;

    public List<ChatMessageFile> storeFiles(List<MultipartFile> files, ChatMessage message) {
        if (files == null || files.isEmpty()) return new ArrayList<>();

        List<ChatMessageFile> storedFiles = new ArrayList<>();
        for (MultipartFile file : files) {
            try {
                ChatMessageFile stored = storeFile(file, message);
                storedFiles.add(stored);
            } catch (IOException e) {
                log.error("Failed to store file: {}", file.getOriginalFilename(), e);
                throw new RuntimeException("Failed to store file: " + file.getOriginalFilename());
            }
        }
        return storedFiles;
    }

    private ChatMessageFile storeFile(MultipartFile file, ChatMessage message) throws IOException {
        String originalName = file.getOriginalFilename();
        String extension = getExtension(originalName);
        String storedName = UUID.randomUUID() + "." + extension;

        Path dirPath = Paths.get(uploadPath);
        Files.createDirectories(dirPath);
        Path filePath = dirPath.resolve(storedName);
        file.transferTo(filePath.toFile());

        return ChatMessageFile.builder()
                .message(message)
                .originalFileName(originalName)
                .storedPath(filePath.toString())
                .fileType(extension.toLowerCase())
                .fileSize(file.getSize())
                .build();
    }

    public String extractTextFromFile(String filePath) {
        String extension = getExtension(filePath).toLowerCase();
        try {
            return switch (extension) {
                case "pdf" -> extractPdfText(filePath);
                case "txt", "csv", "json", "xml", "md", "java", "py", "js", "ts",
                     "c", "cpp", "h", "cs", "rb", "go", "rs", "sh", "sql", "html", "css" ->
                    Files.readString(Paths.get(filePath));
                default -> "[File content cannot be read as text: " + getFileName(filePath) + "]";
            };
        } catch (IOException e) {
            log.error("Failed to read file: {}", filePath, e);
            return "[Error reading file: " + getFileName(filePath) + "]";
        }
    }

    private String extractPdfText(String filePath) throws IOException {
        try (PDDocument document = Loader.loadPDF(new java.io.File(filePath))) {
            PDFTextStripper stripper = new PDFTextStripper();
            return stripper.getText(document);
        }
    }

    private String getExtension(String fileName) {
        if (fileName == null) return "bin";
        int dot = fileName.lastIndexOf('.');
        return dot >= 0 ? fileName.substring(dot + 1) : "bin";
    }

    private String getFileName(String path) {
        return Paths.get(path).getFileName().toString();
    }
}
