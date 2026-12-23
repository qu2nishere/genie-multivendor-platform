// DTO snake_case (API_SPEC 11.20).
export interface BankTransactionDto {
  id: number;
  sepay_id: number;
  transfer_type: 'IN' | 'OUT';
  amount: number;
  content: string | null;
  reference_code: string | null;
  transaction_date: string | null;
  status: 'UNMATCHED' | 'MATCHED' | 'IGNORED';
  note: string | null;
  reason: string | null;
  retry_count: number;
  auto_retry: boolean;
  created_at: string;
}
