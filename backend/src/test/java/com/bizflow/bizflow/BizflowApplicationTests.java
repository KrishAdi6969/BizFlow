package com.bizflow.bizflow;

import com.bizflow.bizflow.service.expense.ExpenseHistoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class BizflowApplicationTests {

	@Autowired
	private ExpenseHistoryService expenseHistoryService;

	@Test
	void contextLoads() {
		assertThat(expenseHistoryService).isNotNull();
	}

}
