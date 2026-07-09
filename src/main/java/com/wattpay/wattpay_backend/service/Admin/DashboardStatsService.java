package com.wattpay.wattpay_backend.service.Admin;

import com.wattpay.wattpay_backend.dto.Enums.TransactionStatus;
import com.wattpay.wattpay_backend.dto.Enums.TransactionType;
import com.wattpay.wattpay_backend.dto.responses.ActivityStatsResponse;
import com.wattpay.wattpay_backend.dto.responses.DashboardStatsResponse;
import com.wattpay.wattpay_backend.dto.responses.QuarterlyFlowStatsResponse;
import com.wattpay.wattpay_backend.dto.responses.TransactionTypeSeriesDTO;
import com.wattpay.wattpay_backend.dto.responses.TransactionTypeStatsResponse;
import com.wattpay.wattpay_backend.repository.TransactionRepository;
import com.wattpay.wattpay_backend.repository.UserRepository;
import com.wattpay.wattpay_backend.repository.UserSessionRepository;

import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DashboardStatsService {

    private final UserSessionRepository sessionRepo;
    private final UserRepository userRepo;
    private final TransactionRepository transactionRepo;

    public DashboardStatsResponse getStats() {

        long totalSessions = sessionRepo.countBy();
        long liveSessions = sessionRepo.countByActiveTrue();

        long totalUsers = userRepo.countBy();

        long totalTransactions = transactionRepo.countBy();
        long pendingTransactions =
                transactionRepo.countByStatus(TransactionStatus.PENDING);

        return new DashboardStatsResponse(
                totalSessions,
                liveSessions,
                totalUsers,
                totalTransactions,
                pendingTransactions
        );
        
    }


    public ActivityStatsResponse getActivityStats(String range) {
        if ("month".equalsIgnoreCase(range)) {
            return monthlyStats();
        }
        return dailyStats();
    }

    private ActivityStatsResponse dailyStats() {

        // Start of current week (Monday at 00:00)
        LocalDateTime from = LocalDate.now()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .atStartOfDay();

        Map<LocalDate, Long> users =
                toDailyMap(userRepo.countUsersByDay(from));
        Map<LocalDate, Long> txs =
                toDailyMap(transactionRepo.countTransactionsByDay(from));

        List<String> labels = new ArrayList<>();
        List<Long> userCounts = new ArrayList<>();
        List<Long> txCounts = new ArrayList<>();

        // Loop from Monday → Sunday (7 days)
        for (int i = 0; i < 7; i++) {
            LocalDate day = from.toLocalDate().plusDays(i);

            labels.add(day.getDayOfWeek().name().substring(0, 3));
            userCounts.add(users.getOrDefault(day, 0L));
            txCounts.add(txs.getOrDefault(day, 0L));
        }

        return new ActivityStatsResponse(labels, userCounts, txCounts);
    }

    private ActivityStatsResponse monthlyStats() {
        int year = LocalDate.now().getYear();

        Map<Integer, Long> users = toMonthMap(userRepo.countUsersByMonth(year));
        Map<Integer, Long> txs = toMonthMap(transactionRepo.countTransactionsByMonth(year));

        List<String> labels = new ArrayList<>();
        List<Long> userCounts = new ArrayList<>();
        List<Long> txCounts = new ArrayList<>();

        for (int m = 1; m <= 12; m++) {
            labels.add(Month.of(m).name().substring(0, 3));
            userCounts.add(users.getOrDefault(m, 0L));
            txCounts.add(txs.getOrDefault(m, 0L));
        }

        return new ActivityStatsResponse(labels, userCounts, txCounts);
    }

    private Map<LocalDate, Long> toDailyMap(List<Object[]> rows) {
        return rows.stream().collect(Collectors.toMap(
            r -> ((java.sql.Date) r[0]).toLocalDate(),
            r -> (Long) r[1]
        ));
    }

    private Map<Integer, Long> toMonthMap(List<Object[]> rows) {
        return rows.stream().collect(Collectors.toMap(
            r -> (Integer) r[0],
            r -> (Long) r[1]
        ));
    }


    public TransactionTypeStatsResponse transactionTypesLast2Weeks() {

        LocalDate startDate = LocalDate.now().minusDays(13);
        LocalDateTime from = startDate.atStartOfDay();

        List<Object[]> rows =
                transactionRepo.countByDayAndPaymentType(from);

        // paymentType -> (date -> count)
        Map<String, Map<LocalDate, Long>> grouped = new HashMap<>();

        for (Object[] row : rows) {
            // ✅ FIX: convert sql.Date → LocalDate
            java.sql.Date sqlDate = (java.sql.Date) row[0];
            LocalDate date = sqlDate.toLocalDate();

            String paymentType = (String) row[1];
            Long count = (Long) row[2];

            grouped
                .computeIfAbsent(paymentType, k -> new HashMap<>())
                .put(date, count);
        }

        List<String> labels = new ArrayList<>();
        List<TransactionTypeStatsResponse.Series> series = new ArrayList<>();

        List<LocalDate> days = new ArrayList<>();
        for (int i = 0; i < 14; i++) {
            LocalDate day = startDate.plusDays(i);
            days.add(day);
            labels.add(day.getDayOfWeek().name().substring(0, 3));
        }

        for (var entry : grouped.entrySet()) {
            List<Long> data = new ArrayList<>();
            for (LocalDate day : days) {
                data.add(entry.getValue().getOrDefault(day, 0L));
            }

            series.add(
                new TransactionTypeStatsResponse.Series(
                    entry.getKey(), data
                )
            );
        }

        return new TransactionTypeStatsResponse(labels, series);
    }


    public QuarterlyFlowStatsResponse quarterlyInflowOutflow() {

        LocalDate today = LocalDate.now();

        int currentQuarter = (today.getMonthValue() - 1) / 3 + 1;

        LocalDate quarterStart = LocalDate.of(
                today.getYear(),
                Month.of((currentQuarter - 1) * 3 + 1),
                1
        );

        LocalDate quarterEnd = quarterStart.plusMonths(3).minusDays(1);

        LocalDateTime from = quarterStart.atStartOfDay();
        LocalDateTime to = quarterEnd.plusDays(1).atStartOfDay(); // safer than 23:59:59

        // 🔹 Updated query should return: month, type, count, sum(amount)
        List<Object[]> rows = transactionRepo.aggregateQuarterlyFlow(from, to);

        Map<Integer, Long> inflowCount = new HashMap<>();
        Map<Integer, Long> outflowCount = new HashMap<>();
        Map<Integer, BigDecimal> inflowAmount = new HashMap<>();
        Map<Integer, BigDecimal> outflowAmount = new HashMap<>();

        for (Object[] row : rows) {
            int month = ((Number) row[0]).intValue(); // month number
            TransactionType type = (TransactionType) row[1];
            long count = ((Number) row[2]).longValue();
            BigDecimal sum = (BigDecimal) row[3];

            if (type == TransactionType.CREDIT) {
                inflowCount.put(month, count);
                inflowAmount.put(month, sum);
            } else if (type == TransactionType.DEBIT) {
                outflowCount.put(month, count);
                outflowAmount.put(month, sum);
            }
        }

        List<String> labels = new ArrayList<>();
        List<Long> inflowCountData = new ArrayList<>();
        List<Long> outflowCountData = new ArrayList<>();
        List<BigDecimal> inflowAmountData = new ArrayList<>();
        List<BigDecimal> outflowAmountData = new ArrayList<>();

        for (int i = 0; i < 3; i++) {
            LocalDate monthDate = quarterStart.plusMonths(i);
            int monthKey = monthDate.getMonthValue();

            labels.add(monthDate.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH));

            inflowCountData.add(inflowCount.getOrDefault(monthKey, 0L));
            outflowCountData.add(outflowCount.getOrDefault(monthKey, 0L));

            inflowAmountData.add(inflowAmount.getOrDefault(monthKey, BigDecimal.ZERO));
            outflowAmountData.add(outflowAmount.getOrDefault(monthKey, BigDecimal.ZERO));
        }

        return new QuarterlyFlowStatsResponse(
                labels,
                inflowCountData,
                outflowCountData,
                inflowAmountData,
                outflowAmountData
        );
    }

}
