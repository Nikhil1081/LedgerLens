"""Builds eval/northwind_retail_policy.pdf, a FICTIONAL bank policy used for demos and the golden-question eval.

Northwind Cooperative Bank does not exist and these rules are invented for testing. Do not treat them as
regulatory guidance. Each section is placed on a fixed page so the golden set can check page citations.

  python eval/make_sample_policy.py
"""

from __future__ import annotations

import pathlib

from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import getSampleStyleSheet
from reportlab.platypus import PageBreak, Paragraph, SimpleDocTemplate, Spacer

OUT = pathlib.Path(__file__).resolve().parent / "northwind_retail_policy.pdf"

PAGES: list[tuple[str, list[str]]] = [
    ("Northwind Cooperative Bank: Retail Banking Operations Policy", [
        "FICTIONAL DOCUMENT. Northwind Cooperative Bank is an invented institution. This policy exists only to "
        "demonstrate and test the LedgerLens copilot and is not regulatory guidance.",
        "1. Purpose and scope. This policy sets the operating rules for retail savings and current accounts, "
        "including customer due diligence, payment limits, cash handling, transaction monitoring and reporting. "
        "It applies to all branch, operations and compliance staff.",
        "Policy owner. The Head of Retail Operations owns this policy. It is reviewed every twelve months, or "
        "sooner when regulation changes. The Principal Officer for anti-money-laundering matters is the Chief "
        "Compliance Officer.",
    ]),
    ("2. Account opening and KYC", [
        "No account may be activated until know-your-customer (KYC) verification is complete. Customers must "
        "provide one officially valid photo identity document and one proof of current address.",
        "Accepted identity documents are a passport, a voter identity card, a driving licence, or an Aadhaar "
        "card submitted with the customer's consent. A PAN card or Form 60 is mandatory for every account.",
        "Customers are assigned a risk category of low, medium or high at onboarding. Periodic re-KYC is required "
        "every 2 years for high-risk customers, every 8 years for medium-risk customers and every 10 years for "
        "low-risk customers.",
        "Accounts for minors below 10 years of age must be operated by a natural or legally appointed guardian.",
    ]),
    ("3. Transfer limits", [
        "The daily transfer limit for retail savings accounts is INR 2,00,000 across all digital channels. "
        "The daily transfer limit for current accounts is INR 10,00,000.",
        "For the first 24 hours after a new beneficiary is added, transfers to that beneficiary are capped at "
        "INR 50,000 in total (cooling period).",
        "Transfers above the daily limit require written approval from the branch manager, who must verify the "
        "customer by a call-back to the registered mobile number before approving.",
        "Customers may lower their own limits at any time through net banking; increases take effect after "
        "4 hours.",
    ]),
    ("4. Cash transactions", [
        "A PAN card must be quoted for any cash deposit of INR 50,000 or more in a single day.",
        "Cash withdrawals at the branch above INR 2,00,000 require the customer to give one working day of notice.",
        "All cash transactions of INR 10,00,000 or more, and series of integrally connected cash transactions "
        "that together exceed INR 10,00,000 in a month, must be included in the Cash Transaction Report (CTR). "
        "The CTR for each month is filed by the 15th day of the following month.",
        "Counterfeit currency detected at the counter must be impounded and recorded in the counterfeit register "
        "the same day.",
    ]),
    ("5. Transaction monitoring", [
        "Automated monitoring scores every transaction. Alerts raised by the monitoring system must be reviewed "
        "by an operations analyst within 3 business days.",
        "Where a transfer or cash-out empties the originating account, staff must place the transaction on hold "
        "and escalate it to the AML desk within 24 hours.",
        "Transfers to a recipient account whose balance does not change, or to an account opened in the last "
        "30 days, must be reviewed as a possible money-mule pattern.",
        "Single transactions above INR 5,00,000 that are inconsistent with the customer's known profile trigger "
        "enhanced due diligence, including a documented source-of-funds check.",
        "Balance discrepancies, where the ledger movement does not reconcile with the transaction amount, are "
        "raised to the reconciliation team the same business day.",
    ]),
    ("6. Suspicious transaction reporting", [
        "If, after review, staff have reason to suspect that a transaction involves proceeds of crime, the AML desk "
        "files a Suspicious Transaction Report (STR) with the Financial Intelligence Unit within 7 working days of "
        "arriving at that conclusion.",
        "Staff must not tell the customer, or anyone else, that an STR has been or may be filed (no tipping-off).",
        "Filing an STR does not by itself require the account to be frozen. Freezing requires approval from the "
        "Principal Officer.",
        "STR decisions, including decisions not to file, are recorded with reasons in the case management system.",
    ]),
    ("7. Dormant and inoperative accounts", [
        "An account with no customer-induced transactions for 2 years is classified as inoperative.",
        "Reactivating an inoperative account requires fresh KYC documents; no reactivation fee is charged.",
        "Customers are notified by letter and SMS three months before an account becomes inoperative.",
        "Balances unclaimed for 10 years are transferred to the depositor education fund, and remain claimable "
        "by the customer at any time.",
    ]),
    ("8. Card disputes and fraud reporting", [
        "Customers who report an unauthorised electronic transaction within 3 working days of being notified "
        "carry zero liability for it.",
        "For reports made between 4 and 7 working days, customer liability is limited to INR 10,000 per transaction.",
        "The disputed amount is credited to the customer as a shadow credit within 10 working days of the report.",
        "Every dispute must be resolved, and the customer told the outcome, within 90 days.",
    ]),
    ("9. Record keeping", [
        "Transaction records are retained for 5 years after the date of the transaction. Customer identification "
        "records are retained for 5 years after the business relationship ends.",
        "Questions asked of internal assistants and the answers given are logged for audit and retained for "
        "1 year.",
        "Access to customer records is logged, and access logs are reviewed monthly by the Information Security team.",
    ]),
]


def build(out: pathlib.Path = OUT) -> pathlib.Path:
    styles = getSampleStyleSheet()
    story = []
    for i, (title, paragraphs) in enumerate(PAGES):
        story.append(Paragraph(title, styles["Title"] if i == 0 else styles["Heading1"]))
        for p in paragraphs:
            story.append(Paragraph(p, styles["BodyText"]))
            story.append(Spacer(1, 8))
        if i < len(PAGES) - 1:
            story.append(PageBreak())
    SimpleDocTemplate(str(out), pagesize=A4, title="Northwind Retail Banking Operations Policy (fictional)").build(story)
    return out


if __name__ == "__main__":
    print(f"Wrote {build()}")
