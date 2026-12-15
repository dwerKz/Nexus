package ro.tuc.ds2026.dtos.builder;

import ro.tuc.ds2026.dtos.DeviceResponseDTO;
import ro.tuc.ds2026.entities.Device;

public class DeviceBuilder {

    private DeviceBuilder() { }

    public static DeviceResponseDTO toDeviceResponseDTO(Device device) {
        return new DeviceResponseDTO(device.getId(), device.getName(), device.getMaxConsumption(),
                device.getDescription(), device.getUserId());
    }
}
