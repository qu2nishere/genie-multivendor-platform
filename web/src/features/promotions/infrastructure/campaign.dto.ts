/** 5.18 `GET /public/campaigns/{slug}`. */
export interface CampaignDto {
  slug: string;
  title: string;
  colour: string;
  pictures: string[];
  intro: string;
  voucher: {
    code: string;
    kind: 'platform' | 'shop' | 'freeship';
    amount_label: string;
    label: string;
  } | null;
  min_discount: number;
  starts_at: string;
  ends_at: string;
}
