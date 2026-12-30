# LandChunks (땅따먹기 월드 생성기)

Paper 26.4.1 / Java 25 용 플러그인입니다.

## 하는 일
- `/landgen` 한 줄이면 `land` 월드를 만들고 30x30(900개) 청크를 청크마다 랜덤 테마로 채웁니다.
  - 테마: 평원, 숲, 바다, 사막, 설원, 산, 늪, 황무지, 마을
- 월드보더는 자동으로 480x480(중심 0,0)으로 설정됩니다.
- 청크 경계를 넘는 물/용암 흐름, 불/잔디 번짐, 나무 성장, 피스톤 밀기를 막습니다.
- `/landgen tp` : 땅 월드로 이동, `/landgen info` : 서 있는 청크의 테마 확인

## 땅 지도
- `/landmap` : 땅 지도 아이템을 받습니다. 손에 들고 있으면 30x30 청크의 주인이 실시간으로 보입니다.
  - 주인 없는 땅은 흰색, 빨강/노랑/파랑/초록 팀 땅은 팀 색, 내 위치는 화살표로 표시됩니다.
  - 위쪽이 북쪽, 오른쪽이 동쪽입니다.
- `/landset <red|yellow|blue|green|none>` : 서 있는 청크의 주인을 바꿉니다 (점령 규칙을 만들기 전 테스트용).
- 땅 주인은 `plugins/LandChunks/owners.yml` 에 저장됩니다.

## 팀과 침입
- `/landteam <닉네임> <red|yellow|blue|green|none>` : 플레이어를 팀에 넣습니다 (`/landteam list` 로 확인). `teams.yml` 에 저장됩니다.
- 남의 땅(다른 팀 소유 청크)에 들어가면:
  - 땅 주인 팀 전원에게 채팅 알림 + 알림음이 갑니다. 같은 사람은 10초 안에 다시 알리지 않습니다.
  - 그 땅에 있는 동안 느려짐 디버프가 걸리고, 땅을 벗어나면 곧 풀립니다.
  - 땅 주인 팀의 지도에 침입자 위치가 빨간 표시로 나옵니다 (다른 팀 지도에는 안 보입니다).
- `config.yml` 의 `intrusion.slow-level` (0=느려짐 I, 1=II, -1=끔), `intrusion.alert-cooldown-seconds` 로 조절합니다.
- 팀이 없는 사람(관리자)은 침입 판정에서 빠집니다. 주인 없는 땅에서도 아무 일도 없습니다.

## 빌드
JDK 25 와 Gradle 이 필요합니다.

    gradle build

결과물은 `build/libs/LandChunks.jar` 이고, 서버의 `plugins/` 폴더에 넣고 재시작하면 됩니다.

GitHub 에 올리면 `.github/workflows/build.yml` 이 자동으로 빌드해서 jar 를 Actions 결과물로 받을 수 있습니다.

## 설정
`plugins/LandChunks/config.yml` 의 `seed` 를 바꾸면 땅 배치가 달라집니다 (월드를 만들기 전에 바꿔야 합니다).

## 월드 다시 만들기
서버를 끄고 `land` 폴더를 지우고, config.yml 의 `created` 를 `false` 로 되돌린 뒤 서버를 켜서 `/landgen` 을 다시 치면 됩니다.
