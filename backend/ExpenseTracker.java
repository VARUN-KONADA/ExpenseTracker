import com.sun.net.httpserver.*;
import java.io.*;
import java.util.*;

public class ExpenseTracker {
    
    private static final int PORT = 8080;
    private static String basePath;
    private static String dataFile;
    
    private static Map<String, User> users = new HashMap<>();
    private static Map<Integer, Transaction> transactions = new HashMap<>();
    private static int transactionIdCounter = 1;
    private static int userIdCounter = 1;
    
    public static void main(String[] args) throws Exception {
        basePath = new File(System.getProperty("user.dir")).getParent();
        dataFile = basePath + "/expense_data.json";
        
        loadData();
        
        System.out.println("========================================");
        System.out.println("  Expense Tracker");
        System.out.println("  Data File: " + dataFile);
        System.out.println("  Starting at: http://localhost:" + PORT);
        System.out.println("========================================");
        
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        
        server.createContext("/api/auth/signup", exchange -> handleSignup(exchange));
        server.createContext("/api/auth/login", exchange -> handleLogin(exchange));
        server.createContext("/api/transactions", exchange -> handleTransactions(exchange));
        server.createContext("/", exchange -> serveStaticFile(exchange));
        
        server.setExecutor(null);
        server.start();
        System.out.println("Server started successfully!");
    }
    
    private static void loadData() {
        try {
            File file = new File(dataFile);
            if (file.exists()) {
                String content = new String(java.nio.file.Files.readAllBytes(file.toPath()));
                Data data = parseData(content);
                if (data != null) {
                    users = data.users != null ? data.users : users;
                    transactions = data.transactions != null ? data.transactions : transactions;
                    transactionIdCounter = data.transactionIdCounter > 0 ? data.transactionIdCounter : 1;
                    userIdCounter = data.userIdCounter > 0 ? data.userIdCounter : 1;
                }
                System.out.println("Data loaded: " + users.size() + " users, " + transactions.size() + " transactions");
            }
        } catch (Exception e) {
            System.out.println("No existing data file, starting fresh");
        }
    }
    
    private static void saveData() {
        try {
            StringBuilder sb = new StringBuilder();
            sb.append("{\"users\":{");
            boolean first = true;
            for (Map.Entry<String, User> e : users.entrySet()) {
                if (!first) sb.append(",");
                sb.append("\"").append(e.getKey()).append("\":{\"id\":").append(e.getValue().id).append(",\"username\":\"").append(e.getValue().username).append("\",\"password\":\"").append(e.getValue().password).append("\"}");
                first = false;
            }
            sb.append("},\"transactions\":[");
            first = true;
            for (Transaction t : transactions.values()) {
                if (!first) sb.append(",");
                sb.append("{\"id\":").append(t.id)
                  .append(",\"userId\":").append(t.userId)
                  .append(",\"type\":\"").append(t.type).append("\"")
                  .append(",\"amount\":").append(t.amount)
                  .append(",\"category\":\"").append(t.category != null ? t.category : "").append("\"")
                  .append(",\"source\":\"").append(t.source != null ? t.source : "").append("\"")
                  .append(",\"description\":\"").append(t.description != null ? t.description : "").append("\"")
                  .append(",\"date\":\"").append(t.date).append("\"}");
                first = false;
            }
            sb.append("],\"transactionIdCounter\":").append(transactionIdCounter);
            sb.append(",\"userIdCounter\":").append(userIdCounter).append("}");
            
            java.nio.file.Files.write(new File(dataFile).toPath(), sb.toString().getBytes());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private static Data parseData(String json) {
        Data d = new Data();
        d.users = new HashMap<>();
        d.transactions = new HashMap<>();
        
        try {
            // Parse users
            int usersStart = json.indexOf("\"users\":{");
            if (usersStart >= 0) {
                int usersEnd = json.indexOf("},\"transactions\"", usersStart);
                if (usersEnd < 0) usersEnd = json.indexOf("},\"expenses\"", usersStart);
                if (usersEnd < 0) usersEnd = json.length();
                String usersJson = json.substring(usersStart + 9, usersEnd);
                String[] userPairs = usersJson.split("\\{\"id\"");
                for (String pair : userPairs) {
                    if (pair.contains("username")) {
                        User u = new User();
                        u.id = Integer.parseInt(extractField(pair, "id"));
                        u.username = extractFieldQuoted(pair, "username");
                        u.password = extractFieldQuoted(pair, "password");
                        d.users.put(u.username, u);
                        d.userIdCounter = Math.max(d.userIdCounter, u.id + 1);
                    }
                }
            }
            
            // Parse transactions
            int transStart = json.indexOf("\"transactions\":[");
            if (transStart >= 0) {
                int transEnd = json.indexOf("],\"", transStart + 16);
                if (transEnd < 0) transEnd = json.indexOf("],\"transactionIdCounter\"");
                if (transEnd < 0) transEnd = json.length();
                String transJson = json.substring(transStart + 16, transEnd);
                String[] items = transJson.split("\\{\"id\"");
                for (String item : items) {
                    if (item.contains("type")) {
                        Transaction t = new Transaction();
                        t.id = Integer.parseInt(extractField(item, "id"));
                        t.userId = Integer.parseInt(extractField(item, "userId"));
                        t.type = extractFieldQuoted(item, "type");
                        t.amount = Double.parseDouble(extractField(item, "amount"));
                        t.category = extractFieldQuoted(item, "category");
                        t.source = extractFieldQuoted(item, "source");
                        t.description = extractFieldQuoted(item, "description");
                        t.date = extractFieldQuoted(item, "date");
                        d.transactions.put(t.id, t);
                        d.transactionIdCounter = Math.max(d.transactionIdCounter, t.id + 1);
                    }
                }
            }
            
            d.transactionIdCounter = extractCounter(json, "transactionIdCounter");
            d.userIdCounter = extractCounter(json, "userIdCounter");
            
        } catch (Exception e) {
            e.printStackTrace();
        }
        return d;
    }
    
    private static String extractField(String json, String field) {
        int idx = json.indexOf("\"" + field + "\":");
        if (idx < 0) return "0";
        int colon = idx + field.length() + 3;
        int end = colon;
        while (end < json.length() && (Character.isDigit(json.charAt(end)) || json.charAt(end) == '.')) end++;
        return json.substring(colon, end).trim();
    }
    
    private static String extractFieldQuoted(String json, String field) {
        int idx = json.indexOf("\"" + field + "\":\"");
        if (idx < 0) return "";
        int start = idx + field.length() + 4;
        int end = start;
        while (end < json.length() && json.charAt(end) != '"') end++;
        return json.substring(start, end);
    }
    
    private static int extractCounter(String json, String field) {
        int idx = json.indexOf("\"" + field + "\":");
        if (idx < 0) return 1;
        int colon = idx + field.length() + 2;
        int end = colon;
        while (end < json.length() && Character.isDigit(json.charAt(end))) end++;
        String val = json.substring(colon, end).trim();
        return val.isEmpty() ? 1 : Integer.parseInt(val);
    }
    
    private static void serveStaticFile(HttpExchange exchange) {
        try {
            String path = exchange.getRequestURI().getPath();
            if (path.equals("/") || path.equals("")) path = "/frontend/index.html";
            
            File file = new File(basePath + "/frontend" + path);
            if (file.exists() && !file.isDirectory()) {
                exchange.getResponseHeaders().set("Content-Type", getContentType(path));
                byte[] content = java.nio.file.Files.readAllBytes(file.toPath());
                exchange.sendResponseHeaders(200, content.length);
                exchange.getResponseBody().write(content);
                return;
            }
            
            file = new File(basePath + path);
            if (file.exists() && !file.isDirectory()) {
                exchange.getResponseHeaders().set("Content-Type", getContentType(path));
                byte[] content = java.nio.file.Files.readAllBytes(file.toPath());
                exchange.sendResponseHeaders(200, content.length);
                exchange.getResponseBody().write(content);
                return;
            }
            
            String notFound = "404 Not Found: " + path;
            exchange.sendResponseHeaders(404, notFound.getBytes().length);
            exchange.getResponseBody().write(notFound.getBytes());
        } catch (Exception e) { e.printStackTrace(); }
        finally { exchange.close(); }
    }
    
    private static String getContentType(String path) {
        if (path.endsWith(".html")) return "text/html";
        if (path.endsWith(".css")) return "text/css";
        if (path.endsWith(".js")) return "application/javascript";
        return "text/plain";
    }
    
    private static void handleSignup(HttpExchange exchange) throws IOException {
        if (!"POST".equals(exchange.getRequestMethod())) { sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}"); return; }
        try {
            String body = readBody(exchange);
            String username = extractJsonValue(body, "username");
            String password = extractJsonValue(body, "password");
            
            if (username == null || password == null || username.isEmpty()) {
                sendResponse(exchange, 400, "{\"error\":\"Username and password required\"}"); return;
            }
            
            if (users.containsKey(username)) {
                sendResponse(exchange, 400, "{\"error\":\"Username already exists\"}"); return;
            }
            
            User user = new User();
            user.id = userIdCounter++;
            user.username = username;
            user.password = password;
            users.put(username, user);
            
            saveData();
            System.out.println("New user: " + username);
            sendResponse(exchange, 200, "{\"id\":" + user.id + ",\"username\":\"" + username + "\"}");
        } catch (Exception e) { sendResponse(exchange, 500, "{\"error\":\"" + e.getMessage() + "\"}"); }
    }
    
    private static void handleLogin(HttpExchange exchange) throws IOException {
        if (!"POST".equals(exchange.getRequestMethod())) { sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}"); return; }
        try {
            String body = readBody(exchange);
            String username = extractJsonValue(body, "username");
            String password = extractJsonValue(body, "password");
            
            User user = users.get(username);
            if (user != null && user.password.equals(password)) {
                sendResponse(exchange, 200, "{\"id\":" + user.id + ",\"username\":\"" + username + "\"}");
            } else {
                sendResponse(exchange, 401, "{\"error\":\"Invalid credentials\"}");
            }
        } catch (Exception e) { sendResponse(exchange, 500, "{\"error\":\"" + e.getMessage() + "\"}"); }
    }
    
    private static void handleTransactions(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        try {
            if ("GET".equals(exchange.getRequestMethod())) {
                int userId = Integer.parseInt(exchange.getRequestURI().getQuery().replace("userId=", ""));
                StringBuilder json = new StringBuilder("[");
                boolean first = true;
                for (Transaction t : transactions.values()) {
                    if (t.userId == userId) {
                        if (!first) json.append(",");
                        json.append("{\"id\":").append(t.id)
                          .append(",\"userId\":").append(t.userId)
                          .append(",\"type\":\"").append(t.type).append("\"")
                          .append(",\"amount\":").append(t.amount)
                          .append(",\"category\":\"").append(escapeJson(t.category != null ? t.category : "")).append("\"")
                          .append(",\"source\":\"").append(escapeJson(t.source != null ? t.source : "")).append("\"")
                          .append(",\"description\":\"").append(escapeJson(t.description != null ? t.description : "")).append("\"")
                          .append(",\"date\":\"").append(t.date).append("\"}");
                        first = false;
                    }
                }
                json.append("]");
                sendResponse(exchange, 200, json.toString());
            } else if ("POST".equals(exchange.getRequestMethod())) {
                String body = readBody(exchange);
                Transaction t = new Transaction();
                t.id = transactionIdCounter++;
                t.userId = Integer.parseInt(extractJsonValue(body, "userId"));
                t.type = extractJsonValue(body, "type");
                t.amount = Double.parseDouble(extractJsonValue(body, "amount"));
                t.category = extractJsonValue(body, "category");
                t.source = extractJsonValue(body, "source");
                t.description = extractJsonValue(body, "description");
                t.date = extractJsonValue(body, "date");
                transactions.put(t.id, t);
                saveData();
                sendResponse(exchange, 200, "{\"id\":" + t.id + "}");
            } else if ("DELETE".equals(exchange.getRequestMethod())) {
                int id = Integer.parseInt(path.substring(path.lastIndexOf("/") + 1));
                transactions.remove(id);
                saveData();
                sendResponse(exchange, 200, "{\"message\":\"Deleted\"}");
            }
        } catch (Exception e) { sendResponse(exchange, 500, "{\"error\":\"" + e.getMessage() + "\"}"); }
    }
    
    private static String readBody(HttpExchange exchange) throws IOException {
        return new String(exchange.getRequestBody().readAllBytes());
    }
    
    private static String extractJsonValue(String json, String key) {
        String searchKey = "\"" + key + "\"";
        int keyIndex = json.indexOf(searchKey);
        if (keyIndex == -1) return "";
        int colonIndex = json.indexOf(":", keyIndex);
        if (colonIndex == -1) return "";
        int startIndex = colonIndex + 1;
        while (startIndex < json.length() && Character.isWhitespace(json.charAt(startIndex))) startIndex++;
        if (startIndex >= json.length()) return "";
        if (json.charAt(startIndex) == '"') {
            int endIndex = json.indexOf("\"", startIndex + 1);
            return endIndex == -1 ? "" : json.substring(startIndex + 1, endIndex);
        } else {
            int endIndex = startIndex;
            while (endIndex < json.length() && json.charAt(endIndex) != ',' && json.charAt(endIndex) != '}') endIndex++;
            return json.substring(startIndex, endIndex).trim();
        }
    }
    
    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
    
    private static void sendResponse(HttpExchange exchange, int status, String body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(status, body.getBytes().length);
        OutputStream os = exchange.getResponseBody();
        os.write(body.getBytes());
        os.close();
    }
    
    static class Data {
        Map<String, User> users = new HashMap<>();
        Map<Integer, Transaction> transactions = new HashMap<>();
        int transactionIdCounter = 1;
        int userIdCounter = 1;
    }
    
    static class User {
        int id;
        String username;
        String password;
    }
    
    static class Transaction {
        int id;
        int userId;
        String type; // "income" or "expense"
        double amount;
        String category;
        String source;
        String description;
        String date;
    }
}
