package com.minhwa.studio.data

enum class FieldType { TEXT, PHONE, MONEY, DATE, CHOICE }

/** 수강신청서의 칸 하나. [aiHint]는 사진을 읽을 때 AI에게 주는 설명이다. */
data class FormField(
    val key: String,
    val label: String,
    val type: FieldType = FieldType.TEXT,
    val options: List<String> = emptyList(),
    val aiHint: String,
)

/**
 * 종이 신청서(강사 보관용)의 칸 목록. 입력 화면과 AI 인식이 모두 이 목록을 사용한다.
 * key는 저장된 데이터와 연결되므로 바꾸지 말 것.
 */
val FORM_FIELDS = listOf(
    FormField("memo", "시작일·시간 메모", aiHint = "제목 '수강 신청서' 주변 여백에 손으로 쓴 메모. 예: '12/23 시작 오후 3~'"),
    FormField("course", "강좌명", aiHint = "'강좌명' 칸"),
    FormField("level", "단계", aiHint = "'단계' 칸. 예: '월 1'"),
    FormField("name", "성명", aiHint = "'성명' 칸의 한국인 실명"),
    FormField("phone", "연락처", FieldType.PHONE, aiHint = "'연락처' 칸. 두 줄로 나뉘어 있어도 이어서 010-0000-0000 형식으로"),
    FormField("tuition", "교육비", FieldType.MONEY, aiHint = "납부내역의 '교육비'. 원 단위 숫자만. 예: '120.000'은 '120000'"),
    FormField("material", "재료비", FieldType.MONEY, aiHint = "납부내역의 '재료비'. 원 단위 숫자만"),
    FormField("validity", "유효기간", aiHint = "납부내역의 '유효기간' 칸"),
    FormField("confirm", "확인", aiHint = "'확인' 칸의 손글씨. 서명이나 동그라미라서 글자로 읽을 수 없으면 '서명 있음'"),
    FormField("payment", "결제 방법", FieldType.CHOICE, listOf("현금", "카드"), aiHint = "(현금)과 (카드) 중 동그라미나 체크로 표시된 쪽. 표시가 없으면 빈 문자열"),
    FormField("applyDate", "신청일", FieldType.DATE, aiHint = "아래쪽 '신청일 20__년 __월 __일'. YYYY-MM-DD 형식으로"),
)
