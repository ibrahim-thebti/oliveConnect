# syntax=docker/dockerfile:1
FROM ghcr.io/basexdb/basex:13

USER root
COPY --chown=basex:basex database/ /opt/basex/init/database/
COPY --chown=basex:basex xml/documents/ /opt/basex/init/xml/documents/

COPY --chmod=755 <<'EOF' /usr/local/bin/start-basex.sh
#!/bin/sh
set -e
if [ -n "$BASEX_ADMIN_PASSWORD" ]; then
  basex -c "ALTER PASSWORD admin $BASEX_ADMIN_PASSWORD"
fi
if [ ! -d /opt/basex/data/olivecollect ]; then
  cd /opt/basex/init/database
  basex initialiser.bxs
fi
exec basexhttp -h8080
EOF

# Windows line endings (CRLF) would break the scripts on Linux
RUN sed -i 's/\r$//' /usr/local/bin/start-basex.sh /opt/basex/init/database/initialiser.bxs

USER basex
ENTRYPOINT ["/usr/local/bin/start-basex.sh"]
CMD []