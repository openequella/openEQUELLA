/*
 * Licensed to The Apereo Foundation under one or more contributor license
 * agreements. See the NOTICE file distributed with this work for additional
 * information regarding copyright ownership.
 *
 * The Apereo Foundation licenses this file to you under the Apache License,
 * Version 2.0, (the "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at:
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
import {
  Box,
  Card,
  CardContent,
  FormControl,
  FormControlLabel,
  Radio,
  RadioGroup,
  Stack,
  Typography,
} from "@mui/material";
import { AdapterLuxon } from "@mui/x-date-pickers/AdapterLuxon";
import { DateTimePicker } from "@mui/x-date-pickers/DateTimePicker";
import { LocalizationProvider } from "@mui/x-date-pickers/LocalizationProvider";
import { AxiosError, AxiosResponse } from "axios";
import { DateTime } from "luxon";
import * as React from "react";
import { useEffect, useImperativeHandle, useState } from "react";
import SettingsListHeading from "../components/SettingsListHeading";
import {
  clearPreLoginNotice,
  getPreLoginNotice,
  PreLoginNotice,
  ScheduleTypeSelection,
  strings,
  submitPreLoginNotice,
  unMarshallPreLoginNotice,
  uploadPreLoginNoticeImage,
} from "../modules/LoginNoticeModule";
import { LoginNoticeConfiguratorProps } from "./LoginNoticeConfigurator";

const RichTextEditor = React.lazy(() => import("../components/RichTextEditor"));

const dateInputFormat = "d MMM yyyy - h:mm a";

const emptyNotice = (): PreLoginNotice => ({
  notice: "",
  scheduleSettings: ScheduleTypeSelection.ON,
  startDate: new Date(),
  endDate: new Date(),
});

const isChanged = (db: PreLoginNotice, current: PreLoginNotice): boolean =>
  db.scheduleSettings !== current.scheduleSettings ||
  db.endDate !== current.endDate ||
  db.startDate !== current.startDate ||
  db.notice !== current.notice;

interface ScheduleSettingsProps {
  /**
   * The notice being edited.
   */
  notice: PreLoginNotice;
  /**
   * Handler for changes to the notice's schedule.
   */
  onChange: (update: Partial<PreLoginNotice>) => void;
}

/**
 * Controls for when the notice is shown: always, never, or between two dates.
 */
const ScheduleSettings = ({
  notice: { scheduleSettings, startDate, endDate },
  onChange,
}: ScheduleSettingsProps) => {
  // eslint-disable-next-line @eslint-react/purity -- whether the notice has expired is checked as of each render
  const isNoticeCurrent = endDate.getTime() > new Date().getTime();

  const handleScheduleTypeSelectionChange = (
    _: React.ChangeEvent<object>,
    value: string,
  ) =>
    onChange({
      scheduleSettings: ScheduleTypeSelection[value as ScheduleTypeSelection],
    });

  const handleStartDateChange = (date: DateTime | null) => {
    if (date) {
      onChange({ startDate: date.toJSDate() });
    }
  };

  const handleEndDateChange = (date: DateTime | null) => {
    if (date) {
      onChange({ endDate: new Date(date.toJSDate()) });
    }
  };

  return (
    <FormControl>
      <Typography color="textSecondary" variant="subtitle1">
        {strings.scheduling.title}
      </Typography>
      <RadioGroup
        row
        value={ScheduleTypeSelection[scheduleSettings]}
        onChange={handleScheduleTypeSelectionChange}
      >
        <FormControlLabel
          value={ScheduleTypeSelection[ScheduleTypeSelection.ON]}
          label={strings.scheduling.alwayson}
          control={<Radio id="onRadioButton" />}
        />
        <FormControlLabel
          value={ScheduleTypeSelection[ScheduleTypeSelection.SCHEDULED]}
          label={strings.scheduling.scheduled}
          control={<Radio id="scheduledRadioButton" />}
        />
        <FormControlLabel
          value={ScheduleTypeSelection[ScheduleTypeSelection.OFF]}
          label={strings.scheduling.disabled}
          control={<Radio id="offRadioButton" />}
        />
      </RadioGroup>

      <div hidden={scheduleSettings !== ScheduleTypeSelection.SCHEDULED}>
        <div hidden={isNoticeCurrent}>
          <Typography color="error" variant="subtitle1">
            {strings.scheduling.expired}
          </Typography>
        </div>
        <Typography color="textSecondary" variant="subtitle1">
          {strings.scheduling.start}
        </Typography>
        <LocalizationProvider dateAdapter={AdapterLuxon}>
          <DateTimePicker
            slotProps={{
              textField: { id: "startDatePicker" },
              toolbar: {
                hidden: false,
              },
            }}
            onChange={handleStartDateChange}
            format={dateInputFormat}
            value={DateTime.fromJSDate(startDate)}
          />

          <Typography color="textSecondary" variant="subtitle1">
            {strings.scheduling.end}
          </Typography>

          <DateTimePicker
            slotProps={{
              textField: { id: "endDatePicker" },
            }}
            onChange={handleEndDateChange}
            format={dateInputFormat}
            value={DateTime.fromJSDate(endDate)}
          />
        </LocalizationProvider>
      </div>
    </FormControl>
  );
};

/**
 * Edits the notice shown on the login page, and when it is shown.
 */
const PreLoginNoticeConfigurator = ({
  handleError,
  preventNav,
  ref,
}: LoginNoticeConfiguratorProps) => {
  const [current, setCurrent] = useState<PreLoginNotice>(emptyNotice);
  const [db, setDb] = useState<PreLoginNotice>(emptyNotice);

  useEffect(() => {
    getPreLoginNotice()
      .then((response: AxiosResponse<PreLoginNotice>) => {
        const preLoginNotice = unMarshallPreLoginNotice(response.data);
        if (preLoginNotice.notice !== undefined) {
          setDb(preLoginNotice);
          setCurrent(preLoginNotice);
        }
      })
      .catch((error: AxiosError) => handleError(error));
  }, [handleError]);

  useImperativeHandle(
    ref,
    () => ({
      save: () =>
        (current.notice
          ? submitPreLoginNotice(current)
          : clearPreLoginNotice()
        ).then(() => setDb(current)),
    }),
    [current],
  );

  const updateCurrent = (update: Partial<PreLoginNotice>) => {
    const updated = { ...current, ...update };
    setCurrent(updated);
    preventNav(isChanged(db, updated));
  };

  return (
    <Card>
      <CardContent>
        <SettingsListHeading heading={strings.preLogin.title} />
        <Stack id="preLoginConfig" spacing={2}>
          <Box>
            <React.Suspense fallback={<div>Loading editor...</div>}>
              <RichTextEditor
                htmlInput={current.notice}
                onStateChange={(notice) => updateCurrent({ notice })}
                imageUploadCallBack={uploadPreLoginNoticeImage}
              />
            </React.Suspense>
          </Box>
          <ScheduleSettings notice={current} onChange={updateCurrent} />
        </Stack>
      </CardContent>
    </Card>
  );
};

export default PreLoginNoticeConfigurator;
