/* global config */
// webpack이 전역 객체를 찾는 new Function('return this') 대신 globalThis를 쓰게 한다.
config.output.environment = { ...config.output.environment, globalThis: true };
