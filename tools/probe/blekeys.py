import asyncio,sys,time,uuid
from winrt.windows.devices.bluetooth.genericattributeprofile import *
from winrt.windows.storage.streams import DataWriter
T0=time.time()
def log(*a): print(f"{time.strftime('%H:%M:%S')}",*a,flush=True)
def buf(b): w=DataWriter(); w.write_bytes(bytes(b)); return w.detach_buffer()
async def main(secs):
    r=await GattServiceProvider.create_async(uuid.UUID('03B80E5A-EDE8-4B33-A751-6CE34EC4C700')); p=r.service_provider
    q=GattLocalCharacteristicParameters(); q.characteristic_properties=GattCharacteristicProperties.READ|GattCharacteristicProperties.NOTIFY|GattCharacteristicProperties.WRITE_WITHOUT_RESPONSE
    q.read_protection_level=q.write_protection_level=GattProtectionLevel.PLAIN; q.static_value=None
    c=(await p.service.create_characteristic_async(uuid.UUID('7772E5DB-3868-4112-A1A9-F2669D106BF3'),q)).characteristic
    loop=asyncio.get_running_loop()
    async def rd(a,d):
        x=await a.get_request_async(); x.respond_with_value(buf([])) ; d.complete()
    def onread(s,a): d=a.get_deferral(); asyncio.run_coroutine_threadsafe(rd(a,d),loop)
    c.add_read_requested(onread)
    c.add_subscribed_clients_changed(lambda s,a: log('subscribers',len(c.subscribed_clients)))
    a=GattServiceProviderAdvertisingParameters(); a.is_connectable=True; a.is_discoverable=True; p.start_advertising_with_parameters(a); log('advertising')
    async def send(*m):
        t=int((time.time()-T0)*1000)&0x1FFF; await c.notify_value_async(buf([0x80|t>>7,0x80|t&127,*m])); log('sent',[hex(x) for x in m])
    end=time.time()+secs; n=0
    while time.time()<end:
        await asyncio.sleep(.3)
        if len(c.subscribed_clients):
            await asyncio.sleep(2)
            if n==0:
                for k in (60,64,67): await send(0x90,k,100)
                await asyncio.sleep(2)
                for k in (60,64,67): await send(0x80,k,0)
                await send(0xE0,0,0x60); await asyncio.sleep(1); await send(0xE0,0,0x40)
            await send(0x90,72,90); n+=1; await asyncio.sleep(3)
            if '--drop' in sys.argv: log('vanishing with a note held'); p.stop_advertising(); return
            await send(0x80,72,0)
asyncio.run(main(float(sys.argv[1])))
