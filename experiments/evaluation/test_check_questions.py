"""Run: python -m unittest discover -s experiments/evaluation -p test_*.py"""
import sys
import unittest
from types import SimpleNamespace
from unittest.mock import MagicMock, patch

import check_questions as checks


class EvidenceTextTest(unittest.TestCase):
    def test_pdf_ligatures_match_plain_text(self):
        self.assertEqual(checks.norm("The ﬁrst is performance"),
                         checks.norm("The first is performance"))

    def test_line_wrapped_words_match(self):
        self.assertEqual(checks.norm("Some mem-\nory must be allocated"),
                         checks.norm("Some memory must be allocated"))
        self.assertEqual(checks.norm("hidden in- \r\n side"), checks.norm("hidden inside"))

    def test_real_hyphens_and_punctuation_remain_significant(self):
        self.assertNotEqual(checks.norm("run-time"), checks.norm("runtime"))
        self.assertNotEqual(checks.norm("x-y"), checks.norm("xy"))
        self.assertNotEqual(checks.norm("a,b"), checks.norm("ab"))

    def test_case_spacing_and_chinese_still_match(self):
        self.assertEqual(checks.norm("SSCRATCH CSR\n寄存器"), checks.norm("sscratch csr 寄存器"))

    def test_pymupdf_preserves_page_boundaries_and_closes_document(self):
        pdf = MagicMock()
        pages = [SimpleNamespace(get_text=lambda: "第一页"),
                 SimpleNamespace(get_text=lambda: "第二页")]
        pdf.__enter__.return_value = pages
        parser = SimpleNamespace(open=MagicMock(return_value=pdf))
        with patch.dict(sys.modules, {"pymupdf": parser}):
            self.assertEqual(checks.pdf_pages("book.pdf"), ["第一页", "第二页"])
        pdf.__exit__.assert_called_once()

    def test_parser_error_is_not_silently_replaced_by_fallback(self):
        parser = SimpleNamespace(open=MagicMock(side_effect=ValueError("broken PDF")))
        with patch.dict(sys.modules, {"pymupdf": parser}):
            with self.assertRaisesRegex(ValueError, "broken PDF"):
                checks.pdf_pages("broken.pdf")

    def test_poppler_fallback_preserves_empty_middle_page(self):
        output = SimpleNamespace(stdout="第一页\f\f第三页\f".encode("utf-8"))
        with patch.dict(sys.modules, {"pymupdf": None}), \
                patch("shutil.which", return_value="pdftotext"), \
                patch("subprocess.run", return_value=output):
            self.assertEqual(checks.pdf_pages("book.pdf"), ["第一页", "", "第三页"])

    def test_pypdf_fallback_when_other_extractors_are_unavailable(self):
        reader = lambda _: SimpleNamespace(pages=[
            SimpleNamespace(extract_text=lambda: "正文"),
            SimpleNamespace(extract_text=lambda: None)])
        with patch.dict(sys.modules, {"pymupdf": None, "pypdf": SimpleNamespace(PdfReader=reader)}), \
                patch("shutil.which", return_value=None):
            self.assertEqual(checks.pdf_pages("book.pdf"), ["正文", ""])


if __name__ == "__main__":
    unittest.main()
