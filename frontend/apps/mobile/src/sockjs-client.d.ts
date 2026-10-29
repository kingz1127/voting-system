declare module 'sockjs-client' {
  type SockJSConstructor = new (
    url: string,
    _reserved?: unknown,
    options?: object,
  ) => WebSocket;

  const SockJS: SockJSConstructor;
  export default SockJS;
} 