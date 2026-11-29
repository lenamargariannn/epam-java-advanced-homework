# grpc-ping

Module 2 homework, gRPC part: a gRPC server and two clients, one in Java and one in Python, all built from
`proto/ping.proto`.

| Directory | Content |
|---|---|
| `proto/` | `ping.proto`, the `ping.v1.PingService` contract |
| `ping-api/` | Maven module that generates the Java messages and stubs from `proto/ping.proto` |
| `ping-server/` | Java server, listens on port 8080 |
| `ping-client/` | Java client |
| `python-client/` | Python client, with stubs generated from the same `proto/ping.proto` |

The server answers `{"message": "Ping"}` with `{"message": "Pong"}`. Any other message fails with the gRPC status
`INVALID_ARGUMENT`. The connection is plaintext HTTP/2 without TLS.

Needs Java 21 or newer. Built with grpc-java 1.85.1 and protobuf 3.25.9. The Python client uses grpcio 1.85.1.

## Build and test

```
./mvnw verify
```

This generates the Java code, runs 6 tests and builds two runnable jars. `PingServerTest` and `PingClientTest` each
start a real server on a free port and call it over TCP.

## Run the server

```
java -jar ping-server/target/ping-server-0.0.1-SNAPSHOT-all.jar          # port 8080
java -jar ping-server/target/ping-server-0.0.1-SNAPSHOT-all.jar 9090     # another port
```

## Run the Java client

```
java -jar ping-client/target/ping-client-0.0.1-SNAPSHOT-all.jar                        # sends Ping to localhost:8080
java -jar ping-client/target/ping-client-0.0.1-SNAPSHOT-all.jar localhost:8080 Hello   # rejected by the server
```

Output:

```
request:  {"message": "Ping"}
response: {"message": "Pong"}
```

```
request:  {"message": "Hello"}
call failed: Status{code=INVALID_ARGUMENT, description=expected message "Ping" but got "Hello", cause=null}
```

## Run the Python client

Needs Python 3.10 or newer. The first three commands create a virtual environment and generate `ping_pb2.py` and
`ping_pb2_grpc.py` from `proto/ping.proto`. The generated files are not committed.

`--clear` empties an existing `.venv` first, so a venv copied from another machine or folder is not reused.
`python -m pip` installs into the same interpreter that runs `protoc` and the client. `.venv/bin/pip` can point to a
different one.

```
cd python-client
python3 -m venv --clear .venv
.venv/bin/python -m pip install -r requirements.txt
.venv/bin/python -m grpc_tools.protoc -I ../proto --python_out=. --grpc_python_out=. ../proto/ping.proto

.venv/bin/python client.py                        # sends Ping to localhost:8080
.venv/bin/python client.py localhost:8080 Hello   # rejected by the server
```

Output:

```
request:  {"message": "Ping"}
response: {"message": "Pong"}
```

```
request:  {"message": "Hello"}
call failed: INVALID_ARGUMENT: expected message "Ping" but got "Hello"
```
