import { useFrameworkInstance } from "../framework/instance";
import { RoomContext } from "./RoomContext";
import { useRoomConnection } from "./useRoom";
import { useRoomPlayback } from "./useRoomPlayback";

export default function RoomProvider({ children }) {
  const { isPartyTune } = useFrameworkInstance();
  const room = useRoomConnection(isPartyTune);
  const playback = useRoomPlayback(room);
  return (
    <RoomContext.Provider value={{ ...room, ...playback }}>
      {children}
    </RoomContext.Provider>
  );
}
