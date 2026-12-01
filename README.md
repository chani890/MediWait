<div align="center">

# MediWait

**환자가 모바일로 접수하고, 자기 차례와 호출을 확인하는 병원 대기열 프로토타입**

[사용 흐름](#사용-흐름) · [주요 기능](#주요-기능) · [구현 포인트](#구현-포인트) · [기술 스택](#기술-스택) · [로컬 실행](#로컬-실행)

</div>

---

## 사용 흐름

환자는 접수한 뒤 창구에 다시 묻지 않고 모바일에서 자기 순서를 확인합니다. 간호사의 접수 확인과 의사의 호출이 **같은 접수 건**에 이어지고, 호출은 환자 화면과 대기 전광판에 표시됩니다.

```mermaid
flowchart LR
    Register["환자<br/>모바일 접수"]
    Confirm["간호사<br/>접수 확인"]
    Wait["환자<br/>대기 순서 확인"]
    Call["의사<br/>다음 환자 호출"]
    Done["의사<br/>진료 완료"]

    Register --> Confirm --> Wait --> Call --> Done
```

| 단계 | 화면에서 일어나는 일 |
| --- | --- |
| **01 · 모바일 접수** | 환자가 접수와 문진을 제출하면 간호사 화면에 새 요청이 표시됩니다. [모바일 접수](src/main/resources/static/patient-registration.html) |
| **02 · 접수 확인 및 대기** | 간호사가 접수를 확인하면 진료 대기열에 올라갑니다. 환자는 모바일에서 자기 순서를 확인합니다. [접수 관리](src/main/resources/static/nurse.html) · [내 대기 현황](src/main/resources/static/my-waiting.html) |
| **03 · 호출** | 의사가 다음 환자를 부르면 모바일에 진료실 입장 안내가 뜨고, 전광판에 현재 호출이 표시됩니다. [진료 화면](src/main/resources/static/doctor.html) · [대기 전광판](src/main/resources/static/waiting-display.html) |
| **04 · 진료 완료** | 의사가 접수를 완료 처리하고 다음 환자를 호출할 수 있습니다. |

## 주요 기능

| 기능 | 제공 범위 |
| --- | --- |
| **접수와 문진** | 환자 직접 접수, 간호사 대리 등록, 문진 및 활력징후 기록 |
| **대기와 호출** | 개인 대기 순서, 진료실 입장 안내, 대기 전광판, 선택적 문자 알림 |
| **진료와 운영** | 처방 기록, 공지 관리, 접수 통계 |

## 구현 포인트

- **접수 상태를 한곳에서 관리** · 접수는 `PENDING → CONFIRMED → CALLED → COMPLETED` 순서로 진행됩니다. 진료 대기 순서는 간호사가 확인한 시각을 기준으로 계산합니다. [접수 서비스](src/main/java/org/example/service/ReceptionService.java)
- **같은 접수 건의 중복 호출 방지** · 환자 호출 시 대기열을 조회하는 트랜잭션에서 잠금을 잡고, 아직 `CONFIRMED`인 접수만 `CALLED`로 갱신합니다. [대기열 조회와 상태 갱신](src/main/java/org/example/repository/ReceptionRepository.java)
- **호출과 대기열 변경을 여러 화면에 전달** · 서버가 STOMP 토픽으로 접수 상태와 호출 이벤트를 발행합니다. 환자 모바일과 전광판은 API를 주기적으로 조회하기도 합니다. [상태 변경 이벤트](src/main/java/org/example/service/RealtimeNotificationService.java)

## 기술 스택

| 구분 | 기술 | 적용한 곳 |
| --- | --- | --- |
| 화면 | HTML, CSS, Vanilla JavaScript | 환자·의료진 화면, 대기 전광판 |
| API | Java, Spring Boot 2.7.18, Spring MVC | 접수·호출·처방·통계 REST API |
| 데이터 | PostgreSQL, Spring Data JPA, Hibernate | 접수 상태와 진료 관련 기록 |
| 실시간 통신 | WebSocket, STOMP, SockJS | 환자 호출과 대기 상태 갱신 |
| 문자 알림 | CoolSMS REST API | 실제 발송을 켠 경우 대기 알림 |
| 빌드·테스트 | Maven Wrapper, JUnit 5 | 프로젝트 빌드와 SMS 모드 테스트 |

## 로컬 실행

<details>
<summary><strong>개발용 PostgreSQL에서 실행하기</strong></summary>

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

**문자 시연은 별도 API 키 없이 가능합니다.** 기본 시뮬레이션 모드는 발송 기록을 로그에 남깁니다. 실제 발송을 사용할 때는 `SMS_API_KEY`, `SMS_API_SECRET`, `SMS_API_FROM`을 지정하고 간호사 화면에서 실제 발송 모드를 켭니다. [SMS 서비스](src/main/java/org/example/service/SmsService.java)
