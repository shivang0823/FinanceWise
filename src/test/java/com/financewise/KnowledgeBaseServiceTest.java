package com.financewise;

import com.financewise.ai.KnowledgeBaseService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KnowledgeBaseServiceTest {

    private KnowledgeBaseService knowledgeBaseService;

    @BeforeEach
    void setUp() {
        knowledgeBaseService = new KnowledgeBaseService();
        knowledgeBaseService.loadGuidelines();
    }

    @Test
    void emergencyFundQueryRetrievesEmergencyFundSizingSection() {
        List<Document> matches = knowledgeBaseService.searchGuidelines(
                "How many months of emergency fund do I need?",
                2
        );
        List<String> titles = knowledgeBaseService.extractSectionTitles(matches);

        assertFalse(titles.isEmpty());
        assertEquals("Emergency Fund Sizing", titles.get(0));
    }

    @Test
    void emiDebtPayoffQueryRetrievesSafeDebtAndEmiRatiosSection() {
        List<Document> matches = knowledgeBaseService.searchGuidelines(
                "EMI debt payoff",
                2
        );
        List<String> titles = knowledgeBaseService.extractSectionTitles(matches);

        assertFalse(titles.isEmpty());
        assertEquals("Safe Debt and EMI Ratios", titles.get(0));
    }

    @Test
    void budgetingAndLifestyleQueriesRetrieveRelevantSections() {
        List<String> budgetTitles = knowledgeBaseService.extractSectionTitles(
                knowledgeBaseService.searchGuidelines("50-30-20 budgeting rule rent wants", 2)
        );
        assertEquals("50-30-20 Budgeting Rule", budgetTitles.get(0));

        List<String> lifestyleTitles = knowledgeBaseService.extractSectionTitles(
                knowledgeBaseService.searchGuidelines("recurring subscription impulse buy lifestyle inflation", 2)
        );
        assertEquals("Lifestyle Inflation and Expense Audits", lifestyleTitles.get(0));
    }

    @Test
    void blankQueryOrNonPositiveTopKReturnsEmptyList() {
        assertTrue(knowledgeBaseService.searchGuidelines("   ", 2).isEmpty());
        assertTrue(knowledgeBaseService.searchGuidelines("emergency fund", 0).isEmpty());
    }
}
