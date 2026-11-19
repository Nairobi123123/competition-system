package com.comp.common;

import java.math.BigDecimal;
import java.util.Set;

public final class BusinessPolicy {

    public static final BigDecimal CREDIT_LIMIT = new BigDecimal("15");
    public static final BigDecimal FUND_SINGLE_LIMIT = new BigDecimal("1000000");
    public static final Set<Long> REGISTRATION_REMIND_DAYS = Set.of(1L, 3L, 7L);
    public static final int TEACHER_REMIND_DAYS = 1;
    public static final int COLLEGE_REMIND_DAYS = 3;
    public static final int REVIEW_REMIND_DAYS = 2;
    public static final int AWARD_REMIND_DAYS = 3;
    public static final int CREDIT_REMIND_DAYS = 3;
    public static final int FUND_REMIND_DAYS = 2;

    private BusinessPolicy() {
    }
}
