package com.parking.web;

import com.parking.model.Membership;
import com.parking.model.ParkingSpot;
import com.parking.model.PaymentMethod;
import com.parking.model.PaymentRecord;
import com.parking.model.SpotType;
import com.parking.model.Ticket;
import com.parking.model.TicketStatus;
import com.parking.model.VehicleType;
import com.parking.repository.BlacklistRepository;
import com.parking.repository.MemberRepository;
import com.parking.repository.PaymentRepository;
import com.parking.repository.SpotRepository;
import com.parking.repository.TicketRepository;
import com.parking.service.BillingService;
import com.parking.service.DiscountService;
import com.parking.service.EntryService;
import com.parking.service.ExceptionService;
import com.parking.service.PaymentService;
import com.parking.service.ReportService;
import com.parking.service.SpotService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * 停車場管理系統內建 Web 伺服器，使用 JDK HttpServer 串接 7 個核心商業服務。
 */
public class ParkingWebServer {
    public static final int DEFAULT_PORT = 8080;

    private final SpotRepository spotRepository = new SpotRepository();
    private final TicketRepository ticketRepository = new TicketRepository();
    private final BlacklistRepository blacklistRepository = new BlacklistRepository();
    private final MemberRepository memberRepository = new MemberRepository();
    private final PaymentRepository paymentRepository = new PaymentRepository();

    private final SpotService spotService = new SpotService(spotRepository);
    private final EntryService entryService =
            new EntryService(spotService, ticketRepository, blacklistRepository);
    private final BillingService billingService = new BillingService();
    private final DiscountService discountService = new DiscountService(memberRepository);
    private final PaymentService paymentService =
            new PaymentService(
                    ticketRepository,
                    paymentRepository,
                    spotService,
                    billingService,
                    discountService);
    private final ExceptionService exceptionService =
            new ExceptionService(
                    ticketRepository,
                    paymentRepository,
                    blacklistRepository,
                    spotService,
                    billingService);
    private final ReportService reportService = new ReportService(paymentRepository, spotService);

    private HttpServer server;

    public ParkingWebServer() {
        seedInitialData();
    }

    public static void main(String[] args) throws IOException {
        int port = DEFAULT_PORT;
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }
        ParkingWebServer webServer = new ParkingWebServer();
        webServer.start(port);
        System.out.println("Parking Management Web Server started at: http://localhost:" + port + "/");
    }

    public void start(int port) throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(Executors.newFixedThreadPool(4));

        server.createContext("/", this::handleIndex);
        server.createContext("/api/spots", this::handleSpots);
        server.createContext("/api/spots/maintenance", this::handleSpotMaintenance);
        server.createContext("/api/tickets", this::handleTickets);
        server.createContext("/api/entry", this::handleEntry);
        server.createContext("/api/billing/quote", this::handleBillingQuote);
        server.createContext("/api/payment", this::handlePayment);
        server.createContext("/api/exit", this::handleExit);
        server.createContext("/api/lost/quote", this::handleLostQuote);
        server.createContext("/api/lost", this::handleLostTicket);
        server.createContext("/api/blacklist", this::handleBlacklist);
        server.createContext("/api/blacklist/add", this::handleBlacklistAdd);
        server.createContext("/api/blacklist/settle", this::handleBlacklistSettle);
        server.createContext("/api/members", this::handleMembers);
        server.createContext("/api/members/add", this::handleMemberAdd);
        server.createContext("/api/reports", this::handleReports);

        server.start();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void seedInitialData() {
        for (int i = 1; i <= 8; i++) {
            spotService.registerSpot(new ParkingSpot(String.format("R-%02d", i), SpotType.REGULAR));
        }
        for (int i = 1; i <= 4; i++) {
            spotService.registerSpot(
                    new ParkingSpot(String.format("E-%02d", i), SpotType.EV_CHARGING));
        }
        for (int i = 1; i <= 6; i++) {
            spotService.registerSpot(
                    new ParkingSpot(String.format("M-%02d", i), SpotType.MOTORCYCLE));
        }
        for (int i = 1; i <= 2; i++) {
            spotService.registerSpot(
                    new ParkingSpot(String.format("A-%02d", i), SpotType.ACCESSIBLE));
        }

        memberRepository.save(
                new Membership(
                        "M-001",
                        "MEM-1001",
                        LocalDate.of(2026, 1, 1),
                        LocalDate.of(2027, 12, 31)));
        blacklistRepository.add("BAD-0001", 300);
    }

    private void handleIndex(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendJson(exchange, 405, errorJson("Method not allowed"));
            return;
        }
        byte[] htmlBytes = loadIndexHtml();
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        exchange.sendResponseHeaders(200, htmlBytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(htmlBytes);
        }
    }

    private byte[] loadIndexHtml() throws IOException {
        try (InputStream is =
                ParkingWebServer.class.getResourceAsStream("/static/index.html")) {
            if (is != null) {
                return is.readAllBytes();
            }
        }
        Path fallback = Path.of("src", "main", "resources", "static", "index.html");
        if (Files.exists(fallback)) {
            return Files.readAllBytes(fallback);
        }
        return "<h1>index.html not found</h1>".getBytes(StandardCharsets.UTF_8);
    }

    private void handleSpots(HttpExchange exchange) throws IOException {
        try {
            List<ParkingSpot> spots = spotService.getAllSpots();
            StringBuilder sb = new StringBuilder();
            sb.append("{\"spots\":[");
            for (int i = 0; i < spots.size(); i++) {
                ParkingSpot s = spots.get(i);
                if (i > 0) {
                    sb.append(',');
                }
                sb.append("{\"spotId\":").append(jsonStr(s.getSpotId()))
                        .append(",\"spotType\":").append(jsonStr(s.getSpotType().name()))
                        .append(",\"status\":").append(jsonStr(s.getStatus().name()))
                        .append('}');
            }
            sb.append("],\"overallOccupancy\":")
                    .append(String.format("%.1f", reportService.calculateOverallOccupancyRate()))
                    .append('}');
            sendJson(exchange, 200, sb.toString());
        } catch (Exception ex) {
            sendJson(exchange, 400, errorJson(ex.getMessage()));
        }
    }

    private void handleSpotMaintenance(HttpExchange exchange) throws IOException {
        try {
            Map<String, String> params = parseBodyParams(exchange);
            String spotId = params.get("spotId");
            boolean maintenance = Boolean.parseBoolean(params.getOrDefault("maintenance", "true"));
            spotService.setMaintenance(spotId, maintenance);
            sendJson(exchange, 200, "{\"ok\":true,\"spotId\":" + jsonStr(spotId) + "}");
        } catch (Exception ex) {
            sendJson(exchange, 400, errorJson(ex.getMessage()));
        }
    }

    private void handleTickets(HttpExchange exchange) throws IOException {
        try {
            List<Ticket> tickets = ticketRepository.findAll();
            StringBuilder sb = new StringBuilder();
            sb.append("{\"tickets\":[");
            for (int i = 0; i < tickets.size(); i++) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append(ticketToJson(tickets.get(i)));
            }
            sb.append("]}");
            sendJson(exchange, 200, sb.toString());
        } catch (Exception ex) {
            sendJson(exchange, 400, errorJson(ex.getMessage()));
        }
    }

    private void handleEntry(HttpExchange exchange) throws IOException {
        try {
            Map<String, String> params = parseBodyParams(exchange);
            String plate = params.get("licensePlate");
            VehicleType vehicleType = VehicleType.valueOf(params.get("vehicleType"));
            LocalDateTime entryTime = parseDateTimeOrNow(params.get("entryTime"));
            boolean accessibleSpot =
                    Boolean.parseBoolean(params.getOrDefault("accessibleSpot", "false"));
            Ticket ticket = entryService.enter(plate, vehicleType, entryTime, accessibleSpot);
            sendJson(exchange, 200, ticketToJson(ticket));
        } catch (Exception ex) {
            sendJson(exchange, 400, errorJson(ex.getMessage()));
        }
    }

    private void handleBillingQuote(HttpExchange exchange) throws IOException {
        try {
            Map<String, String> params = parseBodyParams(exchange);
            String ticketId = params.get("ticketId");
            Ticket ticket =
                    ticketRepository
                            .findById(ticketId)
                            .orElseThrow(
                                    () -> new IllegalArgumentException("Ticket not found: " + ticketId));
            LocalDateTime exitTime = parseDateTimeOrNow(params.get("exitTime"));
            double kwh = Double.parseDouble(params.getOrDefault("chargingKwh", "0"));
            int overtimeMins =
                    Integer.parseInt(params.getOrDefault("chargingOvertimeMinutes", "0"));
            ticket.setChargingKwh(kwh);
            ticket.setChargingOvertimeMinutes(overtimeMins);

            boolean disabledDiscount =
                    Boolean.parseBoolean(params.getOrDefault("disabledDiscount", "false"));
            int receiptAmount = Integer.parseInt(params.getOrDefault("receiptAmount", "0"));
            int receiptHours = discountService.calculateReceiptDeductionHours(receiptAmount);

            int parkingFee =
                    billingService.calculateParkingFee(
                            ticket.getVehicleType(), ticket.getEntryTime(), exitTime);
            int chargingFee =
                    ticket.getVehicleType() == VehicleType.ELECTRIC_CAR
                            ? billingService.calculateChargingFee(kwh, overtimeMins)
                            : 0;
            int hourlyRate =
                    billingService.getUnitRate(ticket.getVehicleType(), ticket.getEntryTime()) * 2;
            String discountName =
                    discountService.resolveAppliedDiscountName(
                            ticket.getLicensePlate(),
                            ticket.getEntryTime(),
                            exitTime,
                            parkingFee,
                            disabledDiscount,
                            receiptHours,
                            hourlyRate);
            int payableAmount =
                    paymentService.calculateAmountDue(
                            ticket, exitTime, disabledDiscount, receiptHours);

            String json =
                    String.format(
                            "{\"ticketId\":%s,\"parkingFee\":%d,\"chargingFee\":%d,"
                                    + "\"receiptHours\":%d,\"appliedDiscount\":%s,\"payableAmount\":%d}",
                            jsonStr(ticket.getTicketId()),
                            parkingFee,
                            chargingFee,
                            receiptHours,
                            jsonStr(discountName),
                            payableAmount);
            sendJson(exchange, 200, json);
        } catch (Exception ex) {
            sendJson(exchange, 400, errorJson(ex.getMessage()));
        }
    }

    private void handlePayment(HttpExchange exchange) throws IOException {
        try {
            Map<String, String> params = parseBodyParams(exchange);
            String ticketId = params.get("ticketId");
            Ticket ticket =
                    ticketRepository
                            .findById(ticketId)
                            .orElseThrow(
                                    () -> new IllegalArgumentException("Ticket not found: " + ticketId));
            ticket.setChargingKwh(Double.parseDouble(params.getOrDefault("chargingKwh", "0")));
            ticket.setChargingOvertimeMinutes(
                    Integer.parseInt(params.getOrDefault("chargingOvertimeMinutes", "0")));

            PaymentMethod method = PaymentMethod.valueOf(params.get("paymentMethod"));
            int tendered = Integer.parseInt(params.getOrDefault("amountTendered", "0"));
            LocalDateTime paymentTime = parseDateTimeOrNow(params.get("paymentTime"));
            boolean disabledDiscount =
                    Boolean.parseBoolean(params.getOrDefault("disabledDiscount", "false"));
            int receiptAmount = Integer.parseInt(params.getOrDefault("receiptAmount", "0"));
            int receiptHours = discountService.calculateReceiptDeductionHours(receiptAmount);

            PaymentRecord record =
                    paymentService.pay(
                            ticketId,
                            method,
                            tendered,
                            paymentTime,
                            disabledDiscount,
                            receiptHours);
            sendJson(exchange, 200, paymentRecordToJson(record));
        } catch (Exception ex) {
            sendJson(exchange, 400, errorJson(ex.getMessage()));
        }
    }

    private void handleExit(HttpExchange exchange) throws IOException {
        try {
            Map<String, String> params = parseBodyParams(exchange);
            String ticketId = params.get("ticketId");
            LocalDateTime exitTime = parseDateTimeOrNow(params.get("exitTime"));
            Ticket updated = paymentService.processExit(ticketId, exitTime);
            sendJson(exchange, 200, ticketToJson(updated));
        } catch (Exception ex) {
            sendJson(exchange, 400, errorJson(ex.getMessage()));
        }
    }

    private void handleLostQuote(HttpExchange exchange) throws IOException {
        try {
            Map<String, String> params = parseBodyParams(exchange);
            String plate = params.get("licensePlate");
            Ticket ticket = applyLostTicketChargingInputs(plate, params);
            LocalDateTime settleTime = parseDateTimeOrNow(params.get("settlementTime"));
            int totalDue = exceptionService.calculateLostTicketFee(plate, settleTime);
            int usageFee = totalDue - ExceptionService.LOST_TICKET_PENALTY;
            String json =
                    String.format(
                            "{\"ticketId\":%s,\"licensePlate\":%s,\"usageFee\":%d,"
                                    + "\"penaltyAmount\":%d,\"totalDue\":%d}",
                            jsonStr(ticket != null ? ticket.getTicketId() : ""),
                            jsonStr(ticket != null ? ticket.getLicensePlate() : plate),
                            usageFee,
                            ExceptionService.LOST_TICKET_PENALTY,
                            totalDue);
            sendJson(exchange, 200, json);
        } catch (Exception ex) {
            sendJson(exchange, 400, errorJson(ex.getMessage()));
        }
    }

    private void handleLostTicket(HttpExchange exchange) throws IOException {
        try {
            Map<String, String> params = parseBodyParams(exchange);
            String plate = params.get("licensePlate");
            applyLostTicketChargingInputs(plate, params);
            PaymentMethod method = PaymentMethod.valueOf(params.get("paymentMethod"));
            int tendered = Integer.parseInt(params.getOrDefault("amountTendered", "0"));
            LocalDateTime settleTime = parseDateTimeOrNow(params.get("settlementTime"));
            PaymentRecord record =
                    exceptionService.settleLostTicket(plate, method, tendered, settleTime);
            sendJson(exchange, 200, paymentRecordToJson(record));
        } catch (Exception ex) {
            sendJson(exchange, 400, errorJson(ex.getMessage()));
        }
    }

    private Ticket applyLostTicketChargingInputs(String plate, Map<String, String> params) {
        double kwh = Double.parseDouble(params.getOrDefault("chargingKwh", "0"));
        int overtimeMins =
                Integer.parseInt(params.getOrDefault("chargingOvertimeMinutes", "0"));
        if (plate == null || plate.isBlank()) {
            return null;
        }
        String normalizedPlate = plate.trim().toUpperCase(Locale.ROOT);
        Ticket ticket =
                ticketRepository
                        .findByLicensePlateAndStatus(normalizedPlate, TicketStatus.LOST)
                        .or(
                                () ->
                                        ticketRepository.findByLicensePlateAndStatus(
                                                normalizedPlate, TicketStatus.PARKED))
                        .orElse(null);
        if (ticket != null) {
            ticket.setChargingKwh(kwh);
            ticket.setChargingOvertimeMinutes(overtimeMins);
        }
        return ticket;
    }

    private void handleBlacklist(HttpExchange exchange) throws IOException {
        Map<String, Integer> all = blacklistRepository.findAll();
        StringBuilder sb = new StringBuilder("{\"items\":[");
        int i = 0;
        for (Map.Entry<String, Integer> entry : all.entrySet()) {
            if (i++ > 0) {
                sb.append(',');
            }
            sb.append("{\"licensePlate\":")
                    .append(jsonStr(entry.getKey()))
                    .append(",\"unpaidAmount\":")
                    .append(entry.getValue())
                    .append('}');
        }
        sb.append("]}");
        sendJson(exchange, 200, sb.toString());
    }

    private void handleBlacklistAdd(HttpExchange exchange) throws IOException {
        try {
            Map<String, String> params = parseBodyParams(exchange);
            String plate = params.get("licensePlate");
            int unpaidAmount = Integer.parseInt(params.getOrDefault("unpaidAmount", "0"));
            exceptionService.addToBlacklist(plate, unpaidAmount);
            sendJson(exchange, 200, "{\"ok\":true}");
        } catch (Exception ex) {
            sendJson(exchange, 400, errorJson(ex.getMessage()));
        }
    }

    private void handleBlacklistSettle(HttpExchange exchange) throws IOException {
        try {
            Map<String, String> params = parseBodyParams(exchange);
            String plate = params.get("licensePlate");
            int paymentAmount = Integer.parseInt(params.getOrDefault("paymentAmount", "0"));
            int change = exceptionService.settleBlacklistBalance(plate, paymentAmount);
            sendJson(exchange, 200, "{\"ok\":true,\"change\":" + change + "}");
        } catch (Exception ex) {
            sendJson(exchange, 400, errorJson(ex.getMessage()));
        }
    }

    private void handleMembers(HttpExchange exchange) throws IOException {
        Map<String, Membership> all = memberRepository.findAll();
        StringBuilder sb = new StringBuilder("{\"members\":[");
        int i = 0;
        for (Membership m : all.values()) {
            if (i++ > 0) {
                sb.append(',');
            }
            sb.append("{\"memberId\":")
                    .append(jsonStr(m.getMemberId()))
                    .append(",\"licensePlate\":")
                    .append(jsonStr(m.getLicensePlate()))
                    .append(",\"startDate\":")
                    .append(jsonStr(m.getStartDate().toString()))
                    .append(",\"expiryDate\":")
                    .append(jsonStr(m.getExpiryDate().toString()))
                    .append('}');
        }
        sb.append("]}");
        sendJson(exchange, 200, sb.toString());
    }

    private void handleMemberAdd(HttpExchange exchange) throws IOException {
        try {
            Map<String, String> params = parseBodyParams(exchange);
            String plate = entryService.validateAndNormalizePlate(params.get("licensePlate"));
            LocalDate start = LocalDate.parse(params.get("startDate"));
            LocalDate expiry = LocalDate.parse(params.get("expiryDate"));
            String id = "M-" + (memberRepository.findAll().size() + 1);
            memberRepository.save(new Membership(id, plate, start, expiry));
            sendJson(exchange, 200, "{\"ok\":true,\"memberId\":" + jsonStr(id) + "}");
        } catch (Exception ex) {
            sendJson(exchange, 400, errorJson(ex.getMessage()));
        }
    }

    private void handleReports(HttpExchange exchange) throws IOException {
        try {
            Map<String, String> query = parseQueryParams(exchange.getRequestURI().getRawQuery());
            LocalDate today = LocalDate.now();
            LocalDate start =
                    query.containsKey("startDate") && !query.get("startDate").isBlank()
                            ? LocalDate.parse(query.get("startDate"))
                            : today.minusDays(7);
            LocalDate end =
                    query.containsKey("endDate") && !query.get("endDate").isBlank()
                            ? LocalDate.parse(query.get("endDate"))
                            : today.plusDays(7);

            ReportService.RevenueSummary summary =
                    reportService.generateRevenueSummary(start, end);
            Map<SpotType, Double> rates = reportService.calculateAllOccupancyRates();

            StringBuilder sb = new StringBuilder();
            sb.append("{\"totalRevenue\":").append(summary.totalRevenue())
                    .append(",\"totalTransactions\":").append(summary.totalTransactions())
                    .append(",\"overallOccupancy\":")
                    .append(String.format("%.1f", reportService.calculateOverallOccupancyRate()))
                    .append(",\"byVehicleType\":{")
                    .append("\"CAR\":").append(summary.revenueByVehicleType().get(VehicleType.CAR))
                    .append(",\"ELECTRIC_CAR\":")
                    .append(summary.revenueByVehicleType().get(VehicleType.ELECTRIC_CAR))
                    .append(",\"MOTORCYCLE\":")
                    .append(summary.revenueByVehicleType().get(VehicleType.MOTORCYCLE))
                    .append("},\"byPaymentMethod\":{")
                    .append("\"CASH\":").append(summary.revenueByPaymentMethod().get(PaymentMethod.CASH))
                    .append(",\"ELECTRONIC\":")
                    .append(summary.revenueByPaymentMethod().get(PaymentMethod.ELECTRONIC))
                    .append("},\"occupancyByType\":{")
                    .append("\"REGULAR\":").append(String.format("%.1f", rates.get(SpotType.REGULAR)))
                    .append(",\"EV_CHARGING\":").append(String.format("%.1f", rates.get(SpotType.EV_CHARGING)))
                    .append(",\"MOTORCYCLE\":").append(String.format("%.1f", rates.get(SpotType.MOTORCYCLE)))
                    .append(",\"ACCESSIBLE\":").append(String.format("%.1f", rates.get(SpotType.ACCESSIBLE)))
                    .append("}}");
            sendJson(exchange, 200, sb.toString());
        } catch (Exception ex) {
            sendJson(exchange, 400, errorJson(ex.getMessage()));
        }
    }

    private LocalDateTime parseDateTimeOrNow(String raw) {
        if (raw == null || raw.isBlank()) {
            return LocalDateTime.now().withSecond(0).withNano(0);
        }
        return LocalDateTime.parse(raw.trim());
    }

    private Map<String, String> parseBodyParams(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        return parseQueryParams(body);
    }

    private Map<String, String> parseQueryParams(String raw) {
        Map<String, String> map = new LinkedHashMap<>();
        if (raw == null || raw.isBlank()) {
            return map;
        }
        for (String pair : raw.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                String key = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                String val = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                map.put(key, val);
            }
        }
        return map;
    }

    private String ticketToJson(Ticket t) {
        return String.format(
                "{\"ticketId\":%s,\"licensePlate\":%s,\"vehicleType\":%s,\"spotId\":%s,"
                        + "\"entryTime\":%s,\"status\":%s,\"paidAmount\":%d}",
                jsonStr(t.getTicketId()),
                jsonStr(t.getLicensePlate()),
                jsonStr(t.getVehicleType().name()),
                jsonStr(t.getSpotId()),
                jsonStr(t.getEntryTime().toString()),
                jsonStr(t.getStatus().name()),
                t.getPaidAmount());
    }

    private String paymentRecordToJson(PaymentRecord r) {
        return String.format(
                "{\"paymentId\":%s,\"ticketId\":%s,\"amountDue\":%d,\"amountPaid\":%d,"
                        + "\"changeAmount\":%d,\"penaltyAmount\":%d,\"paymentMethod\":%s}",
                jsonStr(r.getPaymentId()),
                jsonStr(r.getTicketId()),
                r.getAmountDue(),
                r.getAmountPaid(),
                r.getChangeAmount(),
                r.getPenaltyAmount(),
                jsonStr(r.getPaymentMethod().name()));
    }

    private String errorJson(String message) {
        return "{\"error\":" + jsonStr(message == null ? "Unknown error" : message) + "}";
    }

    private String jsonStr(String value) {
        if (value == null) {
            return "null";
        }
        String escaped =
                value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
        return "\"" + escaped + "\"";
    }

    private void sendJson(HttpExchange exchange, int statusCode, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
