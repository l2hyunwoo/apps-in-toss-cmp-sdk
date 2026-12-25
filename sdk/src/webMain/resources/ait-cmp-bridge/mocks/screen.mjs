let brightness = 0.5;

export default {
  Screen: {
    close: async () => {},
    setAwakeMode: async ({enabled}) => ({enabled}),
    setSecure: async ({enabled}) => ({enabled}),
    setIosSwipeBack: async () => {},
    setBrightness: async options => { brightness = options.brightness; },
    getBrightness: async () => ({brightness}),
    setOrientation: async ({type}) => { console.info(`[CMP] Mock orientation ${type} is not applied.`); },
  },
};
