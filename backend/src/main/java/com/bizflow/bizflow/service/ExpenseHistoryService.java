package com.bizflow.bizflow.service;


import com.bizflow.bizflow.dto.ExpenseHistoryResponse;
import com.bizflow.bizflow.dto.CategoryDto;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.ExpenseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ExpenseHistoryService {

    private final ExpenseRepository repository;
    private final AuthRepository authRepository;

    public ExpenseHistoryResponse getExpenseHistory(String email, LocalDate startDate) {

        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required.");
        }
        Long businessId = authRepository.findBusinessIdByUserEmail(email);
        if (businessId == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No business membership was found.");
        }

        if (startDate == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Start date is required.");
        }

        LocalDate sDate = startDate.withDayOfMonth(1);
        LocalDate eDate = startDate.withDayOfMonth(startDate.lengthOfMonth());

        List<CategoryDto> dto = repository.getHistoryDetails(businessId, sDate, eDate);

        Map<String, BigDecimal> category = dto.stream()
                .collect(Collectors.toMap(
                        CategoryDto::getCategory,
                        cat -> cat.getTotal() != null
                                        ? cat.getTotal() : BigDecimal.ZERO));

        BigDecimal totalAmount = category.values().stream()
                .reduce(BigDecimal.ZERO,BigDecimal::add);

        String monthYear = startDate.format(
                DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH));

        return new ExpenseHistoryResponse(monthYear, category, totalAmount);

    }
}
