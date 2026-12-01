<div align="center">

# MediWait

**모바일 접수부터 진료 완료까지 이어지는 병원 대기 흐름**

같은 접수 건을 환자 모바일, 간호사 접수 화면, 의사 진료 화면과 대기 전광판에서 이어서 처리하는 프로토타입입니다.

[사용 흐름](#사용-흐름) · [주요 기능](#주요-기능) · [기술 스택](#기술-스택) · [시스템 구조](#시스템-구조) · [구현 포인트](#구현-포인트) · [로컬 실행](#로컬-실행) · [SMS 알림](#sms-알림)

`Java` &nbsp; `Spring Boot` &nbsp; `PostgreSQL` &nbsp; `WebSocket / STOMP`

</div>

---

## 사용 흐름

환자는 창구에 다시 묻지 않고 모바일에서 자기 순서를 확인합니다. 간호사가 접수를 확인하면 의사 화면의 대기열에 올라가고, 의사가 환자를 부르면 모바일과 전광판에서 호출을 확인할 수 있습니다.

```mermaid
flowchart LR
    Reception["모바일 접수"]
    Confirm["간호사 확인"]
    Queue["대기 순서 확인"]
    Call["의사 호출"]
    Finish["진료 완료"]
    Reception --> Confirm --> Queue --> Call --> Finish
    Call --> Mobile["환자 모바일에 입장 안내"]
    Call --> Board["전광판에 현재 호출 표시"]
```

| 단계 | 화면에서 일어나는 일 |
| --- | --- |
| **1. 환자가 접수** | [모바일 접수 화면](src/main/resources/static/patient-registration.html)에서 환자 정보와 문진을 제출합니다. 간호사 화면에 새 접수 요청이 표시됩니다. |
| **2. 간호사가 확인** | [접수 관리 화면](src/main/resources/static/nurse.html)에서 요청을 확인하면 해당 건이 진료 대기열에 올라갑니다. 환자는 [내 대기 현황](src/main/resources/static/my-waiting.html)에서 자기 순서를 확인합니다. |
| **3. 의사가 다음 환자 호출** | [진료 화면](src/main/resources/static/doctor.html)에서 다음 환자를 호출합니다. 환자 모바일에는 진료실 입장 안내가 뜨고, [대기 전광판](src/main/resources/static/waiting-display.html)에는 현재 호출이 표시됩니다. |
| **4. 진료 완료** | 의사가 진료를 완료 처리하면 해당 접수 건이 종료되고, 다음 환자를 호출할 수 있습니다. |

이 흐름은 같은 접수 건의 상태를 따라갑니다. **상태 순서** · `PENDING` → `CONFIRMED` → `CALLED` → `COMPLETED`. [접수 상태 처리 코드](src/main/java/org/example/service/ReceptionService.java)

## 주요 기능

| 사용자 | 주요 화면 | 기능 |
| --- | --- | --- |
| **환자** | [모바일 접수](src/main/resources/static/patient-registration.html) · [내 대기 현황](src/main/resources/static/my-waiting.html) | 접수와 문진을 제출하고 대기 순서를 확인합니다. |
| **간호사** | [접수 관리](src/main/resources/static/nurse.html) | 접수 요청을 확인하고, 환자를 직접 등록하거나 활력징후를 기록합니다. |
| **의사** | [진료 화면](src/main/resources/static/doctor.html) | 다음 환자를 호출하고, 진료를 완료하거나 처방 기록을 남깁니다. |
| **대기 공간** | [대기 전광판](src/main/resources/static/waiting-display.html) | 대기 현황과 공지를 표시합니다. |
| **운영** | [홈](src/main/resources/static/home.html) · [접수 관리](src/main/resources/static/nurse.html) | 공지를 관리하고 접수 통계를 확인합니다. |

## 기술 스택

| 구분 | 사용 기술 | 적용한 곳 |
| --- | --- | --- |
| 프런트엔드 | HTML5, CSS3, Vanilla JavaScript | 환자 접수, 의료진 화면, 대기 전광판 |
| 백엔드 | Java(컴파일 타깃 8), Spring Boot 2.7.18, Spring MVC | 접수·호출·처방·통계 REST API |
| 데이터베이스 | PostgreSQL, Spring Data JPA, Hibernate | 환자, 접수 상태, 문진 및 처방 기록 저장 |
| 실시간 통신 | Spring WebSocket, STOMP, SockJS | 대기 순서와 호출 상태 갱신 |
| 문자 알림 | CoolSMS REST API | 실제 발송을 켰을 때 차례 알림 전송 |
| 빌드와 테스트 | Maven Wrapper, JUnit 5 | 프로젝트 빌드와 SMS 모드 회귀 테스트 |

## 시스템 구조

```mermaid
flowchart LR
    Patient["환자 · 모바일 웹"]
    Staff["간호사 · 의사 화면"]
    Board["대기 전광판"]
    API["Spring Boot<br/>REST API · STOMP"]
    DB[("PostgreSQL<br/>접수 · 문진 · 처방")]
    SMS["문자 발송 서비스<br/>실제 발송 모드에서 사용"]

    Patient <-->|접수 · 대기 조회| API
    Staff <-->|접수 확인 · 호출| API
    Board <-->|현황 · 공지 조회| API
    API <-->|Spring Data JPA| DB
    API -->|선택적 대기 알림| SMS
```

## 구현 포인트

- **접수 상태와 대기 순서** · 접수 확인, 다음 환자 호출, 진료 완료를 접수 건의 상태로 관리합니다. 대기 순서는 확인된 접수의 확인 시각을 기준으로 계산합니다. [접수 모델](src/main/java/org/example/model/Reception.java) · [대기열 서비스](src/main/java/org/example/service/WaitingQueueService.java)
- **화면 간 상태 갱신** · 서버가 접수·호출·대기열 변경을 STOMP 토픽으로 발행합니다. 환자 대기 화면과 전광판에는 주기적 조회도 구현돼 있습니다. [이벤트 발행](src/main/java/org/example/service/RealtimeNotificationService.java) · [WebSocket 설정](src/main/java/org/example/config/WebSocketConfig.java)
- **대기 알림 조건** · 문자 알림을 신청한 접수 건이 설정된 대기 순서에 도달하면 발송을 시도합니다. 발송 성공을 기록해 같은 접수 건에 알림이 반복되는 것을 줄입니다. [대기열 서비스](src/main/java/org/example/service/WaitingQueueService.java)

## 로컬 실행

<details>
<summary><strong>별도 PostgreSQL과 문자 시뮬레이션으로 실행하기</strong></summary>

JDK와 로컬 PostgreSQL이 필요합니다. 빈 개발 DB를 만들고 아래 접속 정보를 해당 DB에 맞게 바꿉니다. 시연에는 가상 환자 정보만 사용합니다.

```bash
git clone https://github.com/chani890/MediWait.git
cd MediWait

export SPRING_DATASOURCE_URL='jdbc:postgresql://localhost:5432/mediwait'
export SPRING_DATASOURCE_USERNAME='mediwait'
export SPRING_DATASOURCE_PASSWORD='YOUR_LOCAL_DB_PASSWORD'
export SPRING_SQL_INIT_MODE=never
export SERVER_ADDRESS=127.0.0.1

./mvnw spring-boot:run
```

서버를 실행한 뒤 [환자 접수](http://localhost:8081/patient-registration.html), [대기 전광판](http://localhost:8081/waiting-display.html), [직원 로그인](http://localhost:8081/login.html)을 열 수 있습니다.

</details>

## SMS 알림

**포트폴리오 시연에는 SMS API 계정이나 실제 키가 필요하지 않습니다.** 기본 시뮬레이션 모드는 로그에만 발송을 기록합니다. 접수, 대기 순서 조회, 환자 호출은 이 모드에서도 시연할 수 있습니다. 실제 발송을 쓰려면 서버 환경변수 `SMS_API_KEY`, `SMS_API_SECRET`, `SMS_API_FROM`에 제공사의 키·시크릿·등록된 발신번호를 설정하고, 간호사 화면에서 실제 발송 모드를 켭니다. [SMS 서비스](src/main/java/org/example/service/SmsService.java)
