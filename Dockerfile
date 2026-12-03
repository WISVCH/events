FROM ghcr.io/wisvch/spring-boot-base:2.5.5@sha256:e31b3743e424b517a12c22b9445816b4f75035b53e9ab4cf69f6c38a78c78984
COPY ./build/libs/events.jar /srv/events.jar
CMD ["/srv/events.jar"]
