// Chiến dịch: GET /public/campaigns/{slug}, /slugs (API_SPEC 5.18) — cờ `campaigns`. Chưa mở / đã kết thúc / không có →
// GNE-CMP-4041 (trang trả 404).
import { mockDelay, mockFail } from '@/shared/api/mock';
import { serverHttp } from '@/shared/api/server-http';
import { isMocked } from '@/shared/config/env';
import type { Campaign } from '../domain/campaign.types';
import type { CampaignDto } from './campaign.dto';
import { toCampaign } from './campaign.mapper';
import { CAMPAIGN_DTOS } from './campaign.mock';

const USE_MOCK = isMocked('campaigns');

export async function getCampaign(slug: string): Promise<Campaign> {
  if (USE_MOCK) {
    await mockDelay();
    const hit = CAMPAIGN_DTOS.find((c) => c.slug === slug);
    if (!hit) mockFail('GNE-CMP-4041', { status: 404, message: 'Campaign not found' });
    return toCampaign(hit);
  }
  return toCampaign(await serverHttp<CampaignDto>(`/public/campaigns/${encodeURIComponent(slug)}`));
}

export async function listCampaignSlugs(): Promise<string[]> {
  if (USE_MOCK) return CAMPAIGN_DTOS.map((c) => c.slug);
  return serverHttp<string[]>('/public/campaigns/slugs');
}
