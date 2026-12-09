package ch.wisv.events.admin.utils;

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/**
 * Forms of the Exact export pages that edit several rows at once.
 */
public final class ExactForms {

    private ExactForms() {
    }

    /** GL accounts and Btw-codes the treasurer fills in for committees and products on the export page. */
    @Getter
    @Setter
    public static class Choices {
        private List<CommitteeAccount> committees = new ArrayList<>();
        private List<Choice> choices = new ArrayList<>();
    }

    /** What the treasurer fills in for one committee and product title. */
    @Getter
    @Setter
    public static class Choice {
        private String committee;
        private String productTitle;
        private Integer glAccount;
        private String vatCode;
    }

    /** GL accounts of all committees. */
    @Getter
    @Setter
    public static class CommitteeAccounts {
        private List<CommitteeAccount> rows = new ArrayList<>();
    }

    /** GL account of one committee. */
    @Getter
    @Setter
    public static class CommitteeAccount {
        private String committee;
        private Integer glAccount;
        private boolean perProduct;
    }

    /** All membership types, plus an empty row to add one. */
    @Getter
    @Setter
    public static class MembershipTypes {
        private List<MembershipType> rows = new ArrayList<>();
    }

    /** One membership type. */
    @Getter
    @Setter
    public static class MembershipType {
        private String label;
        private Integer currentYearAccount;
        private Integer reserveAccount;
        private boolean delete;
    }

    /** All saved product GL accounts and Btw-codes. */
    @Getter
    @Setter
    public static class Mappings {
        private List<Mapping> rows = new ArrayList<>();
    }

    /** GL account and Btw-code of one committee and product title. */
    @Getter
    @Setter
    public static class Mapping {
        private String committee;
        private String productTitle;
        private Integer glAccount;
        private String vatCode;
        private boolean delete;
    }
}
