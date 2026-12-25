// Trang chính sách tĩnh. Nội dung từng trang nằm ở content/<slug>.html (sửa thẳng ở đó), ở đây chỉ có
// menu và tiêu đề. HTML là tệp trong repo, không nhận đầu vào người dùng nên render bằng set:html an toàn.
// Con số phải khớp Policy_Voucher_Commission_Escrow_Refund.md và Policy_Thanh_Toan_Toi_Thieu.md.
import type { PolicyGroupDto } from './policies.dto';

const files = import.meta.glob<string>('./content/*.html', {
  query: '?raw',
  import: 'default',
  eager: true,
});

function content(slug: string): string {
  const html = files[`./content/${slug}.html`];
  if (!html) throw new Error(`Thiếu nội dung trang chính sách: ${slug}`);
  return html;
}

export const POLICY_GROUPS: PolicyGroupDto[] = [
  {
    title: 'Chăm sóc khách hàng',
    slug: 'cham-soc-khach-hang',
    pages: [
      {
        slug: 'help-center',
        legacy_id: 'help-center',
        name: 'Trung tâm trợ giúp',
        title: 'Trung tâm trợ giúp',
        html: content('help-center'),
      },
      {
        slug: 'buying-guide',
        legacy_id: 'buying-guide',
        name: 'Hướng dẫn mua hàng',
        title: 'Hướng dẫn mua sắm an toàn',
        html: content('buying-guide'),
      },
      {
        slug: 'shipping',
        legacy_id: 'shipping',
        name: 'Vận chuyển & Giao nhận',
        title: 'Vận chuyển & Giao nhận',
        html: content('shipping'),
      },
      {
        slug: 'returns',
        legacy_id: 'returns',
        name: 'Trả hàng & Hoàn tiền',
        title: 'Chính sách Trả hàng & Hoàn tiền',
        html: content('returns'),
      },
      {
        slug: 'warranty',
        legacy_id: 'warranty',
        name: 'Chính sách bảo hành',
        title: 'Chính sách bảo hành',
        html: content('warranty'),
      },
      {
        slug: 'consumer-protection',
        legacy_id: 'consumer-protection',
        name: 'Bảo vệ người tiêu dùng',
        title: 'Chính sách Bảo vệ Người tiêu dùng',
        html: content('consumer-protection'),
      },
      {
        slug: 'dispute-resolution',
        legacy_id: 'dispute-resolution',
        name: 'Giải quyết tranh chấp',
        title: 'Giải quyết tranh chấp (Khiếu nại)',
        html: content('dispute-resolution'),
      },
    ],
  },
  {
    title: 'Về Genie',
    slug: 've-genie',
    pages: [
      {
        slug: 'about',
        legacy_id: 'about',
        name: 'Giới thiệu Genie',
        title: 'Giới thiệu về Genie',
        html: content('about'),
      },
      {
        slug: 'careers',
        legacy_id: 'careers',
        name: 'Tuyển dụng',
        title: 'Tuyển dụng tại Genie',
        html: content('careers'),
      },
      {
        slug: 'terms',
        legacy_id: 'terms',
        name: 'Điều khoản dịch vụ',
        title: 'Điều khoản dịch vụ (Terms of Service)',
        html: content('terms'),
      },
      {
        slug: 'privacy',
        legacy_id: 'privacy',
        name: 'Chính sách bảo mật',
        title: 'Chính sách bảo mật',
        html: content('privacy'),
      },
      {
        slug: 'cookie-policy',
        legacy_id: 'cookie-policy',
        name: 'Chính sách Cookie',
        title: 'Chính sách Cookie',
        html: content('cookie-policy'),
      },
      {
        slug: 'intellectual-property',
        legacy_id: 'intellectual-property',
        name: 'Sở hữu trí tuệ & Bản quyền',
        title: 'Chính sách Sở hữu Trí tuệ & Bản quyền',
        html: content('intellectual-property'),
      },
      {
        slug: 'shop-chinh-hang',
        legacy_id: 'shop-chinh-hang',
        name: 'Shop Chính Hãng',
        title: 'Shop Chính Hãng - Sàn Chính Hãng',
        html: content('shop-chinh-hang'),
      },
    ],
  },
  {
    title: 'Thanh toán',
    slug: 'thanh-toan',
    pages: [
      {
        slug: 'cod',
        legacy_id: 'cod',
        name: 'Thanh toán khi nhận hàng (COD)',
        title: 'Thanh toán khi nhận hàng (COD)',
        html: content('cod'),
      },
      {
        slug: 'vnpay-vietqr',
        legacy_id: 'vnpay-vietqr',
        name: 'VNPay & chuyển khoản VietQR',
        title: 'Thanh toán VNPay & chuyển khoản VietQR',
        html: content('vnpay-vietqr'),
      },
    ],
  },
  {
    title: 'Quy chế & Pháp lý',
    slug: 'quy-che-phap-ly',
    pages: [
      {
        slug: 'marketplace-regulations',
        legacy_id: 'marketplace-regulations',
        name: 'Quy chế hoạt động Sàn TMĐT',
        title: 'Quy chế hoạt động Sàn TMĐT Genie',
        html: content('marketplace-regulations'),
      },
      {
        slug: 'prohibited-items',
        legacy_id: 'prohibited-items',
        name: 'Hàng hóa cấm & Kiểm duyệt',
        title: 'Hàng hóa cấm & Chính sách Kiểm duyệt',
        html: content('prohibited-items'),
      },
      {
        slug: 'anti-fraud',
        legacy_id: 'anti-fraud',
        name: 'Chống gian lận & Fake review',
        title: 'Chính sách Chống gian lận & Thao túng đánh giá',
        html: content('anti-fraud'),
      },
      {
        slug: 'advertising-policy',
        legacy_id: 'advertising-policy',
        name: 'Chính sách Quảng cáo',
        title: 'Chính sách Quảng cáo & Khuyến mãi (LazAds)',
        html: content('advertising-policy'),
      },
      {
        slug: 'product-safety',
        legacy_id: 'product-safety',
        name: 'An toàn sản phẩm đặc thù',
        title: 'An toàn Sản phẩm Đặc thù',
        html: content('product-safety'),
      },
    ],
  },
  {
    title: 'Kênh Người bán',
    slug: 'kenh-nguoi-ban',
    pages: [
      {
        slug: 'seller-terms',
        legacy_id: 'seller-terms',
        name: 'Điều khoản Người bán',
        title: 'Điều khoản Người bán (Seller Terms & Conditions)',
        html: content('seller-terms'),
      },
      {
        slug: 'commission-rates',
        legacy_id: 'commission-rates',
        name: 'Bảng hoa hồng & Phí dịch vụ',
        title: 'Bảng Hoa hồng & Phí dịch vụ',
        html: content('commission-rates'),
      },
      {
        slug: 'thanh-toan-dam-bao-vendor-policy',
        legacy_id: 'Thanh toán Đảm bảo-vendor-policy',
        name: 'Chính sách Thanh toán Đảm bảo cho Người bán',
        title: 'Chính sách Thanh toán Đảm bảo cho Người bán',
        html: content('thanh-toan-dam-bao-vendor-policy'),
      },
      {
        slug: 'tax-policy',
        legacy_id: 'tax-policy',
        name: 'Thuế & Hóa đơn Người bán',
        title: 'Chính sách Thuế & Hóa đơn Người bán',
        html: content('tax-policy'),
      },
    ],
  },
];
