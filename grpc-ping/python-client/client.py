"""Sends one message to the ping server and prints the reply.

Usage: python client.py [host:port] [message]

ping_pb2 and ping_pb2_grpc are generated from ../proto/ping.proto, the same file
the Java server and Java client are built from. See the README for the command.
"""

import sys

import grpc

import ping_pb2
import ping_pb2_grpc

DEFAULT_TARGET = "localhost:8080"
DEFAULT_MESSAGE = "Ping"
CALL_TIMEOUT_SECONDS = 5


def ping(target: str, message: str) -> str:
    with grpc.insecure_channel(target) as channel:
        stub = ping_pb2_grpc.PingServiceStub(channel)
        response = stub.Ping(ping_pb2.PingRequest(message=message), timeout=CALL_TIMEOUT_SECONDS)
        return response.message


def main() -> int:
    target = sys.argv[1] if len(sys.argv) > 1 else DEFAULT_TARGET
    message = sys.argv[2] if len(sys.argv) > 2 else DEFAULT_MESSAGE

    print(f'request:  {{"message": "{message}"}}')
    try:
        print(f'response: {{"message": "{ping(target, message)}"}}')
    except grpc.RpcError as error:
        print(f"call failed: {error.code().name}: {error.details()}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
