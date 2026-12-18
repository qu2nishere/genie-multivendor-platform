// Ánh xạ dòng sổ cái (API_SPEC 11.9 — 11 tài khoản kế toán thật; plan C10 Q05.04).
import { describe, expect, it } from 'vitest';
import { LEDGER_ACCOUNTS } from '../domain/finance.rules';
import { toLedgerEntry } from './finance.mapper';

const row = (account: string, event_type = 'ESCROW_IN') => ({
  seq: 1,
  created_at: '2026-06-08T14:22:07+07:00',
  event_type,
  reference: 'TR-20260608-000141',
  account,
  debit: null,
  credit: 778000,
});

describe('finance.mapper — sổ cái', () => {
  it('nhận đủ 11 tài khoản của backend', () => {
    expect(LEDGER_ACCOUNTS).toHaveLength(11);
    for (const a of LEDGER_ACCOUNTS) expect(toLedgerEntry(row(a))?.account).toBe(a);
  });
  it('bỏ dòng có tài khoản / sự kiện lạ', () => {
    expect(toLedgerEntry(row('CASH'))).toBeNull();
    expect(toLedgerEntry(row('BANK', 'NOPE'))).toBeNull();
  });
});
