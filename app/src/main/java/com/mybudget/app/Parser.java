package com.mybudget.app;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads Indian bank / UPI / card SMS alerts. Pure Java so it can be unit tested. */
public final class Parser {

    public static final class Tx {
        public double amt;
        public boolean income;
        public String merchant = "";
        public String mode = "Bank";
        public String acct = "";
    }

    private static final int CI = Pattern.CASE_INSENSITIVE;

    // ---- amounts ----
    private static final String NUM = "(\\d[\\d,]*(?:\\.\\d{1,2})?)";
    private static final Pattern[] AMT = {
        Pattern.compile("(?<![a-z])(?:rs|inr)\\.?\\s*[:\\-]?\\s*(?:of\\s*)?" + NUM, CI),
        Pattern.compile("\u20b9\\s*[:\\-]?\\s*" + NUM, CI),
        Pattern.compile("(?<![a-z])(?:amt|amount)\\.?\\s*(?:of|sent|paid|debited|credited|received)?\\s*[:\\-]?\\s*(?:rs\\.?|inr)?\\s*" + NUM, CI),
        Pattern.compile(NUM + "\\s*(?:/-)?\\s*(?:rs|inr)(?![a-z])", CI),
        Pattern.compile("\\b(?:debited|credited|withdrawn|spent|paid|sent|received|deposited|dr|cr)\\b\\.?\\s*(?:by|for|with|of|:)?\\s*" + NUM + "(?![\\d/\\-a-z])", CI),
    };
    private static final Pattern FOREIGN = Pattern.compile("(?<![a-z])(?:usd|eur|gbp|aed|sgd|thb|myr|aud|cad|jpy|chf)\\s*[:\\-]?\\s*\\d", CI);
    private static final Pattern BAL_WORDS = Pattern.compile(
        "(avl|avail|available|bal|balance|limit|lmt|outstanding|o/s|total due|min(?:imum)? (?:amt|amount)? ?due|clear bal|ledger|credit limit|reward|points)", CI);

    // ---- direction ----
    private static final Pattern DEBIT_KW = Pattern.compile(
        "\\b(debited|debit|spent|paid|payment of|purchase|purchased|withdrawn|withdrawal|withdrew|sent|transferred|trf|deducted|charged|auto-?debit|autopay|swiped|dr)\\b", CI);
    private static final Pattern CREDIT_KW = Pattern.compile(
        "\\b(credited|credit|received|deposited|refund(?:ed)?|reversed|reversal|cashback|cr)\\b", CI);
    private static final Pattern CREDIT_TO_OTHER = Pattern.compile(
        "credited\\s+to\\s+(?!your\\b|a/c|ac\\b|acct|account|xx|x{2}|\\*)", CI);

    // ---- things that are NOT a completed payment ----
    private static final Pattern NOT_DONE = Pattern.compile(
        "(will be (?:debited|credited|deducted|charged)|to be (?:debited|credited|deducted)|going to be debited|\\bfailed\\b|\\bfailure\\b|unsuccessful|declined|not successful|could not be|cancel+ed|\\brejected\\b|has requested|requested (?:money|payment|rs|inr)|collect request|payment request|request(?:ed)? you|pending approval|approve (?:the )?request|is due\\b|payment due|due (?:on|by|date)|min(?:imum)? (?:amt|amount) due|total (?:amt|amount) due|pay (?:now|by|before)|bill (?:generated|is)|statement (?:is|for)|\\bscheduled\\b|reminder)", CI);
    private static final Pattern OTP = Pattern.compile("\\b(otp|one[- ]time (?:password|pin)|verification code|auth(?:entication)? code|cvv)\\b", CI);
    private static final Pattern DONE_VERB = Pattern.compile("\\b(debited|credited|spent|withdrawn|deposited|has been (?:debited|credited|paid)|was (?:debited|credited)|paid successfully|successfully)\\b", CI);
    private static final Pattern PROMO = Pattern.compile(
        "(\\boffer\\b|pre-?approved|apply now|\\bwin\\b|congratulations|discount|% ?off|voucher|coupon|download the app|install|lucky|loan up to|get up to|limited time|\\bemi offer|upgrade)", CI);
    private static final Pattern EVIDENCE = Pattern.compile(
        "(a/c|\\bac\\b|acct|account|card|\\bupi\\b|vpa|imps|neft|rtgs|\\butr\\b|\\btxn\\b|transaction|\\bref\\b|ref no|refno|\\bxx+\\d|x{2,}\\d|\\*{2,}\\d|ending|wallet|\\batm\\b|\\bpos\\b|nach|\\bemi\\b|mandate|\\bbank\\b|passbook|a/c no)", CI);
    private static final Pattern STRONG_ID = Pattern.compile(
        "(a/c|\\bac\\b|acct|account|card|\\bupi\\b|vpa|\\bxx+\\d|x{2,}\\d|\\*{2,}\\d|ending|\\bref\\b|refno|ref no|\\butr\\b|\\bimps\\b|\\bneft\\b)", CI);
    private static final Pattern PHONE_SENDER = Pattern.compile("^\\+?[0-9 \\-]{8,}$");

    // ---- details ----
    private static final Pattern ACCT1 = Pattern.compile(
        "(?:a/c|\\bac\\b|acct?|account|card)(?:\\s*(?:no\\.?|number|ending(?: with| in)?|end(?:s)? with|xx+|x+|\\*+|:|-|#))*\\s*[xX*]*\\s*(\\d{3,4})(?!\\d)", CI);
    private static final Pattern ACCT2 = Pattern.compile("ending\\s*(?:with|in|:)?\\s*(\\d{4})(?!\\d)", CI);
    private static final Pattern ACCT3 = Pattern.compile("(?:xx+|\\*{2,}|x{2,})\\s*(\\d{3,4})(?!\\d)", CI);

    private static final String STOP =
        "(?=\\s+(?:on|dt|dated|ref|refno|via|upi|using|avl|avail|available|bal|a/c|ac|acct|from|txn|if|call|not|thru|through|is|was|with|for|has|your|utr|imps|neft|date|time|trf|at|total|never|dial|sms|to)\\b|\\s+\\d|\\.(?:\\s|$)|[,;:(/]|$)";
    private static final String NAME = "([A-Za-z][A-Za-z0-9 .&'_*\\-]{1,34}?)";
    private static final String NOT_ME = "(?!(?:your|you|a/c|ac|acct|account|card|the|xx|bank|vpa|upi|rs|inr|ref|date|a\\b)\\b)";
    private static final Pattern M_UPI1 = Pattern.compile("upi[/\\-](?:[a-z0-9]{2,5}[/\\-])?\\d{6,}[/\\-]" + "([A-Za-z][A-Za-z0-9 .&]{1,35}?)(?=[/\\-]|\\s{2,}|\\s+(?:not|if|ref|avl|bal)\\b|[.,;]|$)", CI);
    private static final Pattern M_INFO = Pattern.compile("info[:\\-]\\s*(?:upi[/\\-][a-z0-9/\\-]*[/\\-])?([A-Za-z][A-Za-z0-9 .&*/]{2,40}?)(?=\\.\\s|\\s{2}|\\s+(?:avl|bal)\\b|$)", CI);
    private static final Pattern M_TO = Pattern.compile(
        "\\b(?:paid to|sent to|trf to|transfer(?:red)? to|transfer to|credited to|towards|merchant|payee|beneficiary|to)\\s+(?:vpa\\s+)?(?:[A-Za-z0-9._\\-]+@[A-Za-z0-9]+\\s+)?" + NOT_ME + NAME + STOP, CI);
    private static final Pattern M_AT = Pattern.compile(
        "\\b(?:at|@)\\s+" + NOT_ME + "([A-Za-z][A-Za-z0-9 .&'_*\\-]{1,34}?)" + STOP, CI);
    private static final Pattern M_FROM = Pattern.compile(
        "\\b(?:received from|credited by|from|by)\\s+(?:vpa\\s+)?(?:[A-Za-z0-9._\\-]+@[A-Za-z0-9]+\\s+)?" + NOT_ME + NAME + STOP, CI);
    private static final Pattern M_VPA = Pattern.compile("([A-Za-z0-9][A-Za-z0-9._\\-]{1,40})@([A-Za-z]{2,15})\\b", CI);
    private static final Pattern M_CR_BY_SEMI = Pattern.compile(";\\s*([A-Za-z][A-Za-z0-9 .&]{1,30}?)\\s+credited", CI);

    private Parser() {}

    private static String clean(String s) {
        s = s.replace('\u20b9', ' ').replace('\u00a0', ' ').replace('\r', ' ').replace('\n', ' ');
        s = s.replaceAll("(?i)\\b(debit|credit)\\s+cards?\\b", "card");
        s = s.replaceAll("(?i)\\bcredit\\s+limit\\b", "limit");
        return s.replaceAll("\\s+", " ").trim();
    }

    private static double num(String s) {
        try { return Double.parseDouble(s.replace(",", "")); } catch (Exception e) { return -1; }
    }

    private static boolean nearBalance(String t, int start) {
        String w = t.substring(Math.max(0, start - 24), start);
        int dot = Math.max(w.lastIndexOf(". "), w.lastIndexOf(';'));
        if (dot >= 0) w = w.substring(dot + 1);
        return BAL_WORDS.matcher(w).find();
    }

    /** First amount that is not a balance/limit figure. Returns {value, position} or null. */
    private static double[] findAmount(String t) {
        double bestVal = -1; int bestPos = Integer.MAX_VALUE;
        for (Pattern p : AMT) {
            Matcher m = p.matcher(t);
            while (m.find()) {
                if (nearBalance(t, m.start())) continue;
                double v = num(m.group(1));
                if (v <= 0) continue;
                if (m.start() < bestPos) { bestPos = m.start(); bestVal = v; }
                break;
            }
        }
        return bestVal > 0 ? new double[]{bestVal, bestPos} : null;
    }

    private static int nearest(Pattern p, String t, int pos, boolean skipCounterpartyCredit) {
        Matcher m = p.matcher(t);
        int best = -1, bd = Integer.MAX_VALUE;
        while (m.find()) {
            if (skipCounterpartyCredit && CREDIT_TO_OTHER.matcher(t.substring(m.start())).lookingAt()) continue;
            int d = Math.abs(m.start() - pos);
            if (d < bd) { bd = d; best = m.start(); }
        }
        return best < 0 ? -1 : bd;
    }

    private static boolean isPayment(String t) {
        if (NOT_DONE.matcher(t).find()) return false; // "will be debited", "failed", requests, dues
        if (OTP.matcher(t).find() && !DONE_VERB.matcher(t).find()) return false;
        return true;
    }

    /** True when the text looks like a real money message (used for the "check these" list). */
    public static boolean looksFinancial(String raw, String sender) {
        String t = clean(raw == null ? "" : raw);
        if (t.length() < 15) return false;
        if (!isPayment(t)) return false;
        double[] am = findAmount(t);
        if (am == null && !FOREIGN.matcher(t).find()) return false;
        if (!DEBIT_KW.matcher(t).find()) return false;
        if (am != null) {
            Boolean inc = direction(t, (int) am[1]);
            if (inc != null && inc.booleanValue()) return false;
        }
        if (PROMO.matcher(t).find() && !STRONG_ID.matcher(t).find()) return false;
        if (sender != null && PHONE_SENDER.matcher(sender.trim()).matches() && !STRONG_ID.matcher(t).find()) return false;
        return EVIDENCE.matcher(t).find();
    }

    /** TRUE = money came in, FALSE = money went out, null = cannot tell. */
    private static Boolean direction(String t, int pos) {
        int dd = nearest(DEBIT_KW, t, pos, false);
        int cd = nearest(CREDIT_KW, t, pos, true);
        if (dd < 0 && cd < 0) {
            if (Pattern.compile("\\b(txn|transaction|purchase|payment|pos|atm|emi|mandate|card|using|used)\\b", CI).matcher(t).find()) return Boolean.FALSE;
            return null;
        }
        if (dd < 0) return Boolean.TRUE;
        if (cd < 0) return Boolean.FALSE;
        return cd < dd;
    }

    /** Only money that LEAVES the account is tracked. Credits, refunds and loan spam are ignored. */
    public static Tx parse(String raw, String sender) {
        if (raw == null) return null;
        String t = clean(raw);
        if (t.length() < 15 || !isPayment(t)) return null;
        double[] a = findAmount(t);
        if (a == null) return null;
        if (!EVIDENCE.matcher(t).find()) return null;
        if (PROMO.matcher(t).find() && !STRONG_ID.matcher(t).find()) return null;
        if (sender != null && PHONE_SENDER.matcher(sender.trim()).matches() && !STRONG_ID.matcher(t).find()) return null;

        Boolean inc = direction(t, (int) a[1]);
        if (inc == null || inc.booleanValue()) return null;
        boolean income = false;

        Tx x = new Tx();
        x.amt = a[0];
        x.income = income;

        Matcher m = ACCT1.matcher(t);
        if (m.find()) x.acct = "x" + m.group(1);
        else if ((m = ACCT2.matcher(t)).find()) x.acct = "x" + m.group(1);
        else if ((m = ACCT3.matcher(t)).find()) x.acct = "x" + m.group(1);

        String low = t.toLowerCase(Locale.ROOT);
        if (low.contains("upi") || low.contains("vpa") || Pattern.compile("[a-z0-9._\\-]@[a-z]{2,}", CI).matcher(t).find()
                || low.contains("gpay") || low.contains("phonepe") || low.contains("bhim")) x.mode = "UPI";
        else if (low.contains("card") || Pattern.compile("\\b(pos|ecom|swiped)\\b").matcher(low).find()) x.mode = "Card";
        else x.mode = "Bank";

        String name = merchant(t, income);
        if (name.isEmpty()) {
            if (!income && Pattern.compile("\\batm\\b").matcher(low).find()) name = "ATM withdrawal";
            else name = income ? "Income" : "Bank debit";
        }
        x.merchant = name;
        return x;
    }

    private static String tidy(String s) {
        if (s == null) return "";
        s = s.replaceAll("(?i),?\\s+(refno|ref no|ref|upi|via|on|dt)\\b.*$", "").replaceAll("\\s+", " ").trim();
        s = s.replaceAll("^[\\-*./ ]+|[\\-*./ ]+$", "");
        if (s.length() > 30) s = s.substring(0, 30).trim();
        if (s.length() < 2 || s.matches("(?i)(upi|neft|imps|rtgs|nach|atm|pos|bank|ref|txn|cr|dr|a|ac)")) return "";
        if (s.matches("[0-9 ]+")) return "";
        return s;
    }

    private static String merchant(String t, boolean income) {
        Matcher m;
        List<Pattern> order = new ArrayList<Pattern>();
        order.add(M_UPI1);
        order.add(M_INFO);
        if (income) { order.add(M_FROM); order.add(M_CR_BY_SEMI); order.add(M_TO); }
        else { order.add(M_TO); order.add(M_AT); order.add(M_CR_BY_SEMI); }
        for (Pattern p : order) {
            m = p.matcher(t);
            while (m.find()) {
                String s = tidy(m.group(m.groupCount()));
                if (!s.isEmpty()) return s;
            }
        }
        m = M_VPA.matcher(t);
        if (m.find()) return tidy(m.group(1));
        return "";
    }

    private static String esc(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c == '\n') b.append("\\n");
            else if (c == '\r') b.append("\\r");
            else if (c == '\t') b.append("\\t");
            else if (c < 0x20) b.append(' ');
            else b.append(c);
        }
        return b.toString();
    }

    public static String json(Tx x, String raw, long ts, long sid) {
        String amt = (x.amt == Math.floor(x.amt)) ? String.valueOf((long) x.amt) : String.format(Locale.US, "%.2f", x.amt);
        return "{\"a\":" + amt + ",\"t\":\"" + (x.income ? "i" : "e") + "\",\"m\":\"" + esc(x.merchant)
            + "\",\"p\":\"" + x.mode + "\",\"ac\":\"" + esc(x.acct) + "\",\"r\":\"" + esc(raw)
            + "\",\"ts\":" + ts + ",\"sid\":" + sid + "}";
    }

    public static String rawJson(String raw, long ts, long sid) {
        return "{\"r\":\"" + esc(raw) + "\",\"ts\":" + ts + ",\"sid\":" + sid + "}";
    }
}
