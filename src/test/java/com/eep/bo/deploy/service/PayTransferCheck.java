package com.eep.bo.deploy.service;

import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Sheet;

/**
 * 급여이체 은행코드·부가세·엑셀 모양 확인(가짜 값). 실행: java -cp "target/classes;target/test-classes;(poi jar)" com.eep.bo.deploy.service.PayTransferCheck
 */
public class PayTransferCheck {

	public static void main(String[] args) throws Exception {
		String[][] banks = { { "기업은행", "003" }, { "IBK기업", "003" }, { "KB국민은행", "004" }, { "국민", "004" }, { "카카오뱅크", "090" }, { "농협", "011" }, { "NH농협은행", "011" },
				{ "우리은행", "020" }, { "하나은행", "081" }, { "신한은행", "088" }, { "SHINHAN", "088" }, { "케이뱅크", "089" }, { "토스뱅크", "092" }, { "새마을금고", "045" },
				{ "KDB산업은행", "002" }, { "SC제일은행", "023" }, { "iM뱅크", "031" }, { "003", "003" }, { "iM뱅크(대구)", "031" }, { "씨티은행", "027" }, { "저축은행", "050" }, { "신협", "048" }, { "우체국", "071" }, { "수협은행", "007" },
				{ "경남은행", "039" }, { "광주은행", "034" }, { "전북은행", "037" }, { "제주은행", "035" }, { "부산은행", "032" }, { "농협은행", "011" }, { "어느은행", null }, { "", null } };
		for (String[] b : banks) same(PayTransferService.bankCode(b[0]), b[1], b[0]);
		same(PayTransferService.total(1000005, true), 1100005L, "부가세 원 미만 버림");
		same(PayTransferService.total(1000005, false), 1000005L, "부가세 없음");
		same(PayTransferService.accFmt("004", "12345678901234"), "123456-78-901234", "국민 14자리");
		same(PayTransferService.accFmt("090", "3333123456789"), "3333-12-3456789", "카카오 13자리");
		same(PayTransferService.accFmt("004", "123-45-678"), "123-45-678", "- 있으면 그대로");
		same(PayTransferService.accFmt("999", "123456"), "123456", "모르는 은행 그대로");

		Map<String, Object> r = new HashMap<>();
		r.put("BANK_CD", "004"); r.put("ACC_PLAIN", "111-22-333"); r.put("TOTAL", 1100005L); r.put("NAME", "가나상사"); r.put("HOLDER", "가나상사 대표");
		try (HSSFWorkbook wb = new HSSFWorkbook(new ByteArrayInputStream(PayTransferService.build("BIZ", "급여이체명세등록_사업소득_20261215", Arrays.asList(r))))) {
			Sheet s = wb.getSheetAt(0);
			same(s.getSheetName(), "급여이체명세등록_사업소득_20261215", "시트 이름");
			same(s.getRow(0).getCell(0).getStringCellValue(), "004", "은행코드는 글자");
			same(s.getRow(0).getCell(2).getNumericCellValue(), 1100005.0, "금액 숫자");
			same(s.getRow(0).getCell(3).getStringCellValue(), "가나상사 대표", "D 도 예금주(피드백 15)");
			same(s.getRow(0).getCell(4).getStringCellValue(), "가나상사 대표", "E 예금주");
		}
		try (HSSFWorkbook wb = new HSSFWorkbook(new ByteArrayInputStream(PayTransferService.build("PAY", "x", Arrays.asList(r))))) {
			same(wb.getSheetAt(0).getRow(0).getLastCellNum(), (short) 4, "급여는 4칸");
			same(wb.getSheetAt(0).getRow(0).getCell(3).getStringCellValue(), "가나상사", "급여 D 는 이름");
		}
		// 비고: 출산휴가 내역 + 변동 꼬리표는 실지급 차이로, 다른 꼬리표는 L 또는 K
		java.util.Map<String, Object> nr = new java.util.HashMap<>(), nl = new java.util.HashMap<>();
		java.util.List<java.util.Map<String, Object>> fl = new java.util.ArrayList<>();
		java.util.Map<String, Object> f1 = new java.util.HashMap<>(), f2 = new java.util.HashMap<>();
		f1.put("K", "변동");
		f1.put("L", "≠ 지난달 1");
		f1.put("D", "기본 1 → 2 (+1)\n─\n실지급 3,000,000 → 2,500,000 (-500,000)");
		f2.put("K", "일할");
		f2.put("D", "x");
		fl.add(f1);
		fl.add(f2);
		nr.put("FLAGS", fl);
		nr.put("CLAIM_AMT", 2100000L);
		PayTransferService.note(nl, nr, 1635323);
		String nt = String.valueOf(nl.get("NOTE"));
		if (!nt.equals("👶 출산휴가 — 나라 지원금 2,100,000 + 회사 1,635,323 = 3,735,323 · 지난달 대비 -500,000 · 일할")) throw new AssertionError(nt);
		System.out.println("OK PayTransferCheck");
	}

	static void same(Object a, Object b, String what) {
		if (a == null ? b != null : !a.equals(b)) throw new AssertionError(what + ": " + a + " != " + b);
	}
}
