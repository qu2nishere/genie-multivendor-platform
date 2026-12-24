// Góc trên phải trang đăng nhập (prototype auth Panel): nút đổi theme + chọn ngôn ngữ (plan G07.25).
import { LangSwitch } from '@/shared/ui/LangSwitch';
import { ThemePicker } from '@/shared/ui/brand';

export default function AuthTools() {
  return (
    <>
      <ThemePicker className="gn-iconbtn" />
      <LangSwitch />
    </>
  );
}
