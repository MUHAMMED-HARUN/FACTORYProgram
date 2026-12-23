#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
سكربت سيرفر الشبكة المحلية (LAN Server) ببايثون
================================================
يشرح هذا السكربت ويطبّق عملياً آلية تشغيل صفحات (HTML / CSS / JS)
وربطها اختيارياً بسيرفر (Java) بحيث تستطيع جميع الأجهزة المتصلة
بنفس شبكة الواي فاي أو الشبكة المحلية الدخول إليها مباشرة.

كيف تعمل الآلية؟ (4 خطوات رئيسية):
1. الاستماع على العنوان 0.0.0.0 بدلاً من 127.0.0.1 (localhost):
   - العنوان 127.0.0.1 يقبل الاتصالات من جهازك فقط.
   - العنوان 0.0.0.0 يفتح المنفذ على جميع كروت الشبكة (الواي فاي والكيبل)
     ليتمكن أي هاتف أو حاسوب على نفس الشبكة من الوصول إليك.
2. اكتشاف عنوان IP المحلي لجهازك تلقائياً (مثل 192.168.1.15):
   - هذا هو العنوان الذي ستكتبه في متصفح الهاتف للوصول إلى جهازك.
3. تقديم ملفات الواجهة (HTML / CSS / JS):
   - لأن كود JavaScript يعمل داخل متصفح الزائر، يكتفي سيرفر بايثون
     بإرسال الملفات، ويقوم متصفح الهاتف بتشغيلها.
4. جسر اختياري (Reverse Proxy) لسيرفر Java:
   - كود Java لا يُنفَّذ داخل بايثون، بل يعمل كسيرفر مستقل (مثلاً على المنفذ 8080).
   - إذا مرّرت الخيار --java-url، يقوم هذا السكربت بتحويل أي طلب يبدأ بـ /api/
     أو /images/ تلقائياً إلى سيرفر Java، فتعمل الواجهة والـ Backend وصور الفواتير
     على رابط ومنفذ واحد دون مشاكل CORS ودون الحاجة لكتابة localhost داخل كود JS.

أمثلة التشغيل من الطرفية (CMD / PowerShell):
- تشغيل واجهة المشروع على المنفذ 8000 (يختار مجلد frontend تلقائياً إن وُجد):
    python lan_server.py
- تحديد مجلد معيّن ومنفذ مختلف:
    python lan_server.py --dir ./frontend --port 3000
- تشغيل الواجهة مع ربط طلبات /api/ و /images/ بسيرفر Java محلي على المنفذ 8080:
    python lan_server.py --dir ./frontend --port 8000 --java-url http://127.0.0.1:8080
"""

import argparse
import functools
import http.server
import json
import os
import socket
import socketserver
import sys
import urllib.error
import urllib.request


# =====================================================================
# الخطوة 1: اكتشاف عنوان الـ IP المحلي للجهاز على شبكة الواي فاي / LAN
# =====================================================================
def get_local_ip() -> str:
    """
    يكتشف عنوان IPv4 الحقيقي لجهازك على الشبكة المحلية.
    نستخدم اتصال UDP وهمي لمعرفة كرت الشبكة الفعّال دون إرسال أي بيانات فعلية للإنترنت.
    """
    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        sock.connect(("8.8.8.8", 80))
        return sock.getsockname()[0]
    except OSError:
        try:
            return socket.gethostbyname(socket.gethostname())
        except OSError:
            return "127.0.0.1"
    finally:
        sock.close()


# =====================================================================
# الخطوة 2: معالج الطلبات (تقديم ملفات HTML/CSS/JS + جسر Java الاختياري)
# =====================================================================
class LanRequestHandler(http.server.SimpleHTTPRequestHandler):
    """
    معالج HTTP يجمع بين وظيفتين:
    - تقديم الملفات الثابتة (HTML / CSS / JS / صور) من المجلد المحدد.
    - تحويل الطلبات التي تبدأ بـ api_prefix (افتراضياً /api/) أو /images/ إلى سيرفر Java
      في حال تم تفعيل الخيار --java-url.
    - توفير نقطة نهاية /api/lan-info لتعرض الواجهة رابط الشبكة المحلية للمستخدم.
    """

    def __init__(
        self,
        *args,
        directory=None,
        java_url=None,
        api_prefix="/api/",
        proxy_prefixes=("/images/",),
        lan_info=None,
        **kwargs,
    ):
        self.java_url = java_url.rstrip("/") if java_url else None
        self.api_prefix = api_prefix if api_prefix.startswith("/") else f"/{api_prefix}"
        self.proxy_prefixes = tuple(
            p if p.startswith("/") else f"/{p}" for p in (proxy_prefixes or ())
        )
        self.lan_info = lan_info or {}
        super().__init__(*args, directory=directory, **kwargs)

    def _is_lan_info_request(self) -> bool:
        path_only = self.path.split("?", 1)[0]
        return path_only == "/api/lan-info"

    def _should_proxy(self) -> bool:
        if not self.java_url:
            return False
        if self.path.startswith(self.api_prefix):
            return True
        return any(self.path.startswith(prefix) for prefix in self.proxy_prefixes)

    def _send_json(self, status: int, payload: dict) -> None:
        raw = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Cache-Control", "no-store")
        self.send_header("Content-Length", str(len(raw)))
        self.end_headers()
        self.wfile.write(raw)

    def _proxy_to_java(self, method: str) -> None:
        """يمرّر طلب HTTP القادم من الهاتف إلى سيرفر Java ويعيد الرد كما هو."""
        target_url = f"{self.java_url}{self.path}"

        # قراءة جسم الطلب (Body) في حال وجوده (مثل POST / PUT / PATCH)
        content_length = int(self.headers.get("Content-Length", 0))
        body = self.rfile.read(content_length) if content_length > 0 else None

        # نسخ الترويسات المهمة مع استبعاد Host لتجنّب تعارض العناوين
        forward_headers = {}
        for key, value in self.headers.items():
            if key.lower() not in ("host", "connection", "content-length"):
                forward_headers[key] = value

        req = urllib.request.Request(
            target_url,
            data=body,
            headers=forward_headers,
            method=method,
        )

        try:
            with urllib.request.urlopen(req, timeout=30) as resp:
                resp_body = resp.read()
                self.send_response(resp.status)
                for key, value in resp.headers.items():
                    if key.lower() not in ("transfer-encoding", "connection", "content-length"):
                        self.send_header(key, value)
                self.send_header("Content-Length", str(len(resp_body)))
                self.end_headers()
                self.wfile.write(resp_body)

        except urllib.error.HTTPError as err:
            err_body = err.read()
            self.send_response(err.code)
            self.send_header(
                "Content-Type",
                err.headers.get("Content-Type", "application/json; charset=utf-8"),
            )
            self.send_header("Content-Length", str(len(err_body)))
            self.end_headers()
            self.wfile.write(err_body)

        except urllib.error.URLError as err:
            # في حال كان سيرفر Java متوقفاً أو غير شغّال على المنفذ المحدد
            self._send_json(
                502,
                {
                    "error": "تعذّر الاتصال بسيرفر Java",
                    "target": target_url,
                    "details": str(err.reason),
                    "hint": "تأكد من تشغيل سيرفر Java أولاً على العنوان والمنفذ الصحيحين.",
                },
            )

    def do_OPTIONS(self):
        if self._should_proxy():
            self._proxy_to_java("OPTIONS")
        else:
            self.send_response(204)
            self.send_header("Allow", "GET, POST, PUT, DELETE, PATCH, OPTIONS")
            self.end_headers()

    def do_GET(self):
        if self._is_lan_info_request():
            self._send_json(200, self.lan_info)
            return
        if self._should_proxy():
            self._proxy_to_java("GET")
        else:
            super().do_GET()

    def do_POST(self):
        if self._should_proxy():
            self._proxy_to_java("POST")
        else:
            self.send_error(405, "Method Not Allowed (use --java-url for API endpoints)")

    def do_PUT(self):
        if self._should_proxy():
            self._proxy_to_java("PUT")
        else:
            self.send_error(405, "Method Not Allowed")

    def do_DELETE(self):
        if self._should_proxy():
            self._proxy_to_java("DELETE")
        else:
            self.send_error(405, "Method Not Allowed")

    def do_PATCH(self):
        if self._should_proxy():
            self._proxy_to_java("PATCH")
        else:
            self.send_error(405, "Method Not Allowed")


# =====================================================================
# الخطوة 3: سيرفر متعدد الخيوط (Threading) لخدمة عدة أجهزة في نفس الوقت
# =====================================================================
class ReusableThreadingTCPServer(socketserver.ThreadingTCPServer):
    allow_reuse_address = True
    daemon_threads = True


# =====================================================================
# الخطوة 4: تشغيل السيرفر وطباعة عناوين الدخول للأجهزة على الشبكة
# =====================================================================
def default_serve_dir() -> str:
    """يختار مجلد frontend تلقائياً داخل المشروع إن وُجد، وإلا المجلد الحالي."""
    candidate = os.path.join(os.path.dirname(os.path.abspath(__file__)), "frontend")
    return candidate if os.path.isdir(candidate) else "."


def parse_args():
    parser = argparse.ArgumentParser(
        description="سيرفر شبكة محلية ببايثون لتشغيل HTML/CSS/JS مع دعم ربط سيرفر Java."
    )
    parser.add_argument(
        "--dir",
        default=default_serve_dir(),
        help="مسار مجلد ملفات HTML/CSS/JS (الافتراضي: frontend إن وُجد، وإلا المجلد الحالي).",
    )
    parser.add_argument(
        "--port",
        type=int,
        default=8000,
        help="رقم المنفذ الذي سيعمل عليه السيرفر (الافتراضي: 8000).",
    )
    parser.add_argument(
        "--bind",
        default="0.0.0.0",
        help="عنوان الربط الشبكي (0.0.0.0 للسماح بدخول أجهزة الشبكة، 127.0.0.1 لجهازك فقط).",
    )
    parser.add_argument(
        "--java-url",
        default=None,
        help="رابط سيرفر Java الداخلي لتحويل طلبات الـ API والصور إليه (مثال: http://127.0.0.1:8080).",
    )
    parser.add_argument(
        "--api-prefix",
        default="/api/",
        help="بادئة مسارات الـ API التي تُحوّل إلى سيرفر Java (الافتراضي: /api/).",
    )
    return parser.parse_args()


def main():
    args = parse_args()
    serve_dir = os.path.abspath(args.dir)

    if not os.path.isdir(serve_dir):
        print(f"[خطأ] المجلد غير موجود: {serve_dir}", file=sys.stderr)
        sys.exit(1)

    local_ip = get_local_ip()
    lan_url = f"http://{local_ip}:{args.port}" if args.bind == "0.0.0.0" else f"http://{args.bind}:{args.port}"

    lan_info = {
        "ok": True,
        "viaLanProxy": True,
        "localIp": local_ip,
        "port": args.port,
        "bind": args.bind,
        "localUrl": f"http://localhost:{args.port}",
        "lanUrl": lan_url,
        "javaUrl": args.java_url or "",
    }

    handler_class = functools.partial(
        LanRequestHandler,
        directory=serve_dir,
        java_url=args.java_url,
        api_prefix=args.api_prefix,
        proxy_prefixes=("/images/",),
        lan_info=lan_info,
    )

    try:
        with ReusableThreadingTCPServer((args.bind, args.port), handler_class) as httpd:
            print("=" * 64)
            print("  سيرفر الشبكة المحلية يعمل الآن (Python LAN Server)")
            print("=" * 64)
            print(f"  المجلد المقدَّم     : {serve_dir}")
            print(f"  الدخول من جهازك     : http://localhost:{args.port}")
            if args.bind == "0.0.0.0":
                print(f"  الدخول من الشبكة    : {lan_url}")
            else:
                print(f"  عنوان الاستماع      : {lan_url}")

            if args.java_url:
                print(f"  جسر سيرفر Java      : {args.api_prefix}* و /images/*  --->  {args.java_url}")
            else:
                print("  جسر سيرفر Java      : غير مفعّل (أضف --java-url لتفعيله)")

            print("-" * 64)
            print("  تنبيهات سريعة:")
            print("  1) يجب أن يكون الهاتف/الجهاز الآخر على نفس شبكة الواي فاي.")
            print("  2) اسمح لبايثون بالمرور في Windows Firewall (الشبكات الخاصة).")
            print("  3) داخل كود JS استخدم مسارات نسبية (/api/...) بدل localhost.")
            print("  4) لإيقاف السيرفر اضغط Ctrl + C.")
            print("=" * 64)

            httpd.serve_forever()
    except OSError as exc:
        print(f"[خطأ] تعذّر تشغيل السيرفر على المنفذ {args.port}: {exc}", file=sys.stderr)
        print("جرّب منفذاً آخر مثل: python lan_server.py --port 8081", file=sys.stderr)
        sys.exit(1)
    except KeyboardInterrupt:
        print("\nتم إيقاف السيرفر بنجاح.")


if __name__ == "__main__":
    main()
