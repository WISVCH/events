FROM ghcr.io/wisvch/spring-boot-base:2.5.5@sha256:d2e028f6e7a13c57792922f0ac7c8f7944e463ec3fb43d3771f041146c55b601
COPY ./build/libs/events.jar /srv/events.jar
CMD ["/srv/events.jar"]
